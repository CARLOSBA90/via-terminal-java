package com.viaterminaldaemon.service;

import com.viaterminaldaemon.model.AppState;
import com.viaterminaldaemon.model.CommandEntry;
import com.viaterminaldaemon.model.TaskConfig;
import javafx.application.Platform;
import javafx.concurrent.Task;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Orquestador asincrónico de la ejecución de {@link TaskConfig}.
 *
 * <h3>Responsabilidades</h3>
 * <ul>
 *   <li>Crea {@link Task Tasks} de JavaFX que corren en background.</li>
 *   <li>Dispara callbacks de log ({@code onLog}) y de estado ({@code onStateChange})
 *       via el {@code uiDispatcher} inyectado (por defecto: {@link Platform#runLater}).</li>
 *   <li>Gestiona el ciclo de vida del proceso activo para que {@code executeStop}
 *       pueda interrumpirlo de forma segura.</li>
 * </ul>
 *
 * <h3>Testabilidad</h3>
 * El {@code uiDispatcher} es inyectable: en producción se usa {@code Platform::runLater},
 * en tests se pasa {@code Runnable::run} para ejecución síncrona sin toolkit JavaFX.
 */
public class CommandService {

    private final ProcessExecutor executor;
    private final Consumer<String> onLog;
    private final Consumer<AppState> onStateChange;
    private final Consumer<Runnable> uiDispatcher;

    /** Referencia al Task activo en background (null si no hay nada corriendo). */
    private final AtomicReference<Task<Void>> activeTask = new AtomicReference<>(null);

    /** Referencia al Process activo para poder llamar destroy() desde executeStop. */
    private volatile Process activeProcess = null;

    // -------------------------------------------------------------------------
    // Constructores
    // -------------------------------------------------------------------------

    /**
     * Constructor de producción — usa {@link Platform#runLater} como dispatcher.
     *
     * @param executor      Instancia de {@link ProcessExecutor}.
     * @param onLog         Callback de bitácora por cada línea de output.
     * @param onStateChange Callback de estado con el nuevo {@link AppState}.
     */
    public CommandService(ProcessExecutor executor,
                          Consumer<String> onLog,
                          Consumer<AppState> onStateChange) {
        this(executor, onLog, onStateChange, Platform::runLater);
    }

    /**
     * Constructor inyectable (tests) — permite reemplazar el dispatcher de UI.
     *
     * @param executor       Instancia de {@link ProcessExecutor}.
     * @param onLog          Callback de bitácora.
     * @param onStateChange  Callback de estado.
     * @param uiDispatcher   Dispatcher de UI: {@code Platform::runLater} en prod,
     *                       {@code Runnable::run} en tests síncronos.
     */
    public CommandService(ProcessExecutor executor,
                          Consumer<String> onLog,
                          Consumer<AppState> onStateChange,
                          Consumer<Runnable> uiDispatcher) {
        this.executor = executor;
        this.onLog = onLog;
        this.onStateChange = onStateChange;
        this.uiDispatcher = uiDispatcher;
    }

    // -------------------------------------------------------------------------
    // T-021a — executePlay
    // -------------------------------------------------------------------------

    /**
     * Lanza en background la ejecución secuencial de los comandos {@code play} de la tarea.
     *
     * <p>Si algún comando termina con exit code distinto de 0, la cadena se detiene
     * y el estado pasa a {@link AppState#ERROR}.
     *
     * @param task La configuración de tarea a ejecutar.
     */
    public void executePlay(TaskConfig task) {
        Task<Void> bgTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                notifyState(AppState.RUNNING);
                notifyLog("▶ Iniciando: " + task.name());

                for (CommandEntry entry : task.play()) {
                    if (isCancelled()) break;

                    notifyLog("⚙ " + entry.label() + " → " + entry.command());
                    int exitCode = executor.execute(entry, line -> notifyLog("  " + line), process -> activeProcess = process);

                    if (exitCode != 0) {
                        notifyLog("✗ Error (exit " + exitCode + "): " + entry.label());
                        notifyState(AppState.ERROR);
                        return null;
                    }
                }

                if (!isCancelled()) {
                    notifyLog("✓ Completado: " + task.name());
                    notifyState(AppState.DONE);
                }
                return null;
            }

            @Override
            protected void failed() {
                notifyLog("✗ Excepción inesperada: " + getException().getMessage());
                notifyState(AppState.ERROR);
            }
        };

        activeTask.set(bgTask);
        Thread thread = new Thread(bgTask);
        thread.setDaemon(true);
        thread.start();
    }

    // -------------------------------------------------------------------------
    // T-021b — executeStop
    // -------------------------------------------------------------------------

    /**
     * Detiene la ejecución activa.
     *
     * <ol>
     *   <li>Si hay un proceso vivo → llama {@code destroy()} de forma nativa.</li>
     *   <li>Si hay un {@link Task} activo → lo cancela para cortar el bucle de iteración.</li>
     *   <li>Ejecuta los comandos {@code stop} de la tarea en un nuevo hilo background.</li>
     * </ol>
     *
     * @param task La configuración de tarea (para obtener los comandos stop).
     */
    public void executeStop(TaskConfig task) {
        Task<Void> current = activeTask.getAndSet(null);

        if (current != null && current.isRunning()) {
            current.cancel();
        }

        if (activeProcess != null && activeProcess.isAlive()) {
            activeProcess.destroyForcibly();
            notifyLog("■ Proceso nativo interrumpido forzosamente.");
        }

        List<CommandEntry> stopCommands = task.stop();
        if (stopCommands == null || stopCommands.isEmpty()) {
            notifyState(AppState.IDLE);
            return;
        }

        Task<Void> stopTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                notifyLog("■ Ejecutando comandos stop: " + task.name());
                for (CommandEntry entry : stopCommands) {
                    notifyLog("⚙ " + entry.label() + " → " + entry.command());
                    executor.execute(entry, line -> notifyLog("  " + line), process -> activeProcess = process);
                }
                notifyLog("■ Stop completado: " + task.name());
                notifyState(AppState.IDLE);
                return null;
            }

            @Override
            protected void failed() {
                notifyLog("✗ Error en stop: " + getException().getMessage());
                notifyState(AppState.IDLE);
            }
        };

        Thread thread = new Thread(stopTask);
        thread.setDaemon(true);
        thread.start();
    }

    // -------------------------------------------------------------------------
    // T-021c — Helpers de callback (via uiDispatcher)
    // -------------------------------------------------------------------------

    /** Despacha un mensaje de log al hilo de UI de forma segura. */
    private void notifyLog(String message) {
        uiDispatcher.accept(() -> onLog.accept(message));
    }

    /** Despacha un cambio de estado al hilo de UI de forma segura. */
    private void notifyState(AppState state) {
        uiDispatcher.accept(() -> onStateChange.accept(state));
    }
}
