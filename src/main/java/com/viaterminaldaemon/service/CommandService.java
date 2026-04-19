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
 * Orquestador asincrónico para la ejecución de comandos del sistema.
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

    // ── Constructores ──

    /** Constructor default para JavaFX. */
    public CommandService(ProcessExecutor executor,
                          Consumer<String> onLog,
                          Consumer<AppState> onStateChange) {
        this(executor, onLog, onStateChange, Platform::runLater);
    }

    /** Constructor interno/pruebas. */
    public CommandService(ProcessExecutor executor,
                          Consumer<String> onLog,
                          Consumer<AppState> onStateChange,
                          Consumer<Runnable> uiDispatcher) {
        this.executor = executor;
        this.onLog = onLog;
        this.onStateChange = onStateChange;
        this.uiDispatcher = uiDispatcher;
    }

    // ── Handlers ejecución ──

    /** Dispara los command entries serialmente usando multithreading de javafx. */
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



    /** Frena la ejecución si está viva, y corre comandos stop(). */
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

    // ── Callbacks ──

    /** Despacha un mensaje de log al hilo de UI de forma segura. */
    private void notifyLog(String message) {
        uiDispatcher.accept(() -> onLog.accept(message));
    }

    /** Despacha un cambio de estado al hilo de UI de forma segura. */
    private void notifyState(AppState state) {
        uiDispatcher.accept(() -> onStateChange.accept(state));
    }
}
