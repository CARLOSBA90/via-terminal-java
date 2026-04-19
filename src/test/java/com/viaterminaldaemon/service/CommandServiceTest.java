package com.viaterminaldaemon.service;

import com.viaterminaldaemon.model.AppState;
import com.viaterminaldaemon.model.CommandEntry;
import com.viaterminaldaemon.model.TaskConfig;
import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

/**
 * T-022: Pruebas unitarias de {@link CommandService}.
 *
 * <h3>Estrategia de inicialización del Toolkit JavaFX</h3>
 * <ul>
 *   <li>Usa {@link Platform#startup(Runnable)} — la API pública y correcta para proyectos
 *       modulares. {@code JFXPanel} (javafx-swing) no puede acceder a internas de
 *       {@code javafx.base} en contexto modular, causando {@code IllegalAccessError}.</li>
 *   <li>Inyecta un {@link ProcessExecutor} anónimo que simula salidas controladas
 *       (sin I/O real de procesos).</li>
 *   <li>Usa {@link CountDownLatch} para sincronizar callbacks asíncronos sin
 *       timeouts fijos: latch.await() bloquea hasta que llegue el estado esperado.</li>
 * </ul>
 */
class CommandServiceTest {

    // -------------------------------------------------------------------------
    // Inicialización del Toolkit JavaFX (una sola vez por suite)
    // -------------------------------------------------------------------------

    @BeforeAll
    static void initJavaFX() throws InterruptedException {
        // Platform.startup() es la API pública correcta para inicializar el toolkit
        // en proyectos modulares sin necesitar una ventana real ni el módulo javafx.swing.
        CountDownLatch startupLatch = new CountDownLatch(1);
        try {
            Platform.startup(startupLatch::countDown);
        } catch (IllegalStateException e) {
            // El toolkit ya fue iniciado (ej: tests anteriores en la misma JVM)
            startupLatch.countDown();
        }
        startupLatch.await(5, TimeUnit.SECONDS);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    /** Crea un ProcessExecutor que siempre retorna el {@code exitCode} dado sin I/O real. */
    private ProcessExecutor fakeExecutor(int exitCode) {
        return new ProcessExecutor() {
            @Override
            public int execute(CommandEntry entry, Consumer<String> onOutput, java.util.function.Consumer<Process> onProcessStart) {
                onOutput.accept("output simulado de: " + entry.command());
                return exitCode;
            }
        };
    }

    /** Tarea mínima reutilizable en los tests. */
    private TaskConfig simpleTask(String command) {
        return new TaskConfig(
                "test_task",
                "Tarea Test",
                List.of(new CommandEntry("Paso Test", command)),
                List.of(new CommandEntry("Stop Test", "echo stop"))
        );
    }

    // -------------------------------------------------------------------------
    // T-022a: Inyección y ejecución normal (exit 0 → DONE)
    // -------------------------------------------------------------------------

    @Test
    void executePlay_withExitZero_callsDoneState() throws InterruptedException {
        // Arrange
        CountDownLatch latch = new CountDownLatch(1);
        List<AppState> states = new ArrayList<>();
        List<String> logs = new ArrayList<>();

        CommandService service = new CommandService(
                fakeExecutor(0),
                logs::add,
                state -> {
                    states.add(state);
                    if (state == AppState.DONE || state == AppState.ERROR) latch.countDown();
                }
        );

        // Act
        service.executePlay(simpleTask("echo hola"));

        // Assert: esperamos sin timeout fijo — el latch bloquea hasta que llegue DONE o ERROR
        boolean completed = latch.await(5, TimeUnit.SECONDS);

        assertTrue(completed, "El callback de estado nunca llegó");
        assertTrue(states.contains(AppState.RUNNING), "Debe haber transitado por RUNNING");
        assertEquals(AppState.DONE, states.get(states.size() - 1), "El estado final debe ser DONE");
    }

    // -------------------------------------------------------------------------
    // T-022b: Cadena se frena ante exit 1 (sin timeout)
    // -------------------------------------------------------------------------

    @Test
    void executePlay_withExitOne_stopsChainingAndCallsErrorState() throws InterruptedException {
        // Arrange: dos pasos; el primero falla con exit 1
        CountDownLatch latch = new CountDownLatch(1);
        List<AppState> states = new ArrayList<>();
        List<String> executedCommands = new ArrayList<>();

        ProcessExecutor failOnFirst = new ProcessExecutor() {
            private int callCount = 0;

            @Override
            public int execute(CommandEntry entry, Consumer<String> onOutput, java.util.function.Consumer<Process> onProcessStart) {
                executedCommands.add(entry.command());
                return (callCount++ == 0) ? 1 : 0; // primer llamado falla
            }
        };

        TaskConfig twoStepTask = new TaskConfig(
                "fail_task",
                "Tarea con Error",
                List.of(
                        new CommandEntry("Paso 1 (falla)", "exit 1"),
                        new CommandEntry("Paso 2 (nunca debe correr)", "echo segundo")
                ),
                List.of()
        );

        CommandService service = new CommandService(
                failOnFirst,
                msg -> {},
                state -> {
                    states.add(state);
                    if (state == AppState.DONE || state == AppState.ERROR) latch.countDown();
                }
        );

        // Act
        service.executePlay(twoStepTask);
        boolean completed = latch.await(5, TimeUnit.SECONDS);

        // Assert
        assertTrue(completed, "El callback de estado nunca llegó");
        assertEquals(AppState.ERROR, states.get(states.size() - 1), "El estado final debe ser ERROR");
        assertEquals(1, executedCommands.size(), "Solo debe haberse ejecutado el primer comando");
    }

    // -------------------------------------------------------------------------
    // T-022c: executeStop interrumpe y ejecuta comandos stop
    // -------------------------------------------------------------------------

    @Test
    void executeStop_withStopCommands_executesThemAndCallsIdleState() throws InterruptedException {
        // Arrange
        CountDownLatch latch = new CountDownLatch(1);
        List<String> executedCommands = new ArrayList<>();
        List<AppState> states = new ArrayList<>();

        ProcessExecutor trackingExecutor = new ProcessExecutor() {
            @Override
            public int execute(CommandEntry entry, Consumer<String> onOutput, java.util.function.Consumer<Process> onProcessStart) {
                executedCommands.add(entry.command());
                return 0;
            }
        };

        TaskConfig task = new TaskConfig(
                "stop_task",
                "Tarea Stop",
                List.of(),
                List.of(new CommandEntry("Limpiar", "echo cleanup"))
        );

        CommandService service = new CommandService(
                trackingExecutor,
                msg -> {},
                state -> {
                    states.add(state);
                    if (state == AppState.IDLE) latch.countDown();
                }
        );

        // Act
        service.executeStop(task);
        boolean completed = latch.await(5, TimeUnit.SECONDS);

        // Assert
        assertTrue(completed, "El estado IDLE nunca llegó");
        assertTrue(executedCommands.contains("echo cleanup"), "El comando stop debe haberse ejecutado");
        assertEquals(AppState.IDLE, states.get(states.size() - 1));
    }
}
