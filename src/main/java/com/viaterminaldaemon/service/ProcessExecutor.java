package com.viaterminaldaemon.service;

import com.viaterminaldaemon.model.CommandEntry;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.List;
import java.util.function.Consumer;

/**
 * Wrapper seguro sobre {@link ProcessBuilder} para ejecutar comandos de shell.
 *
 * <h3>Decisiones de diseño</h3>
 * <ul>
 *   <li><b>Detección de OS en tiempo de ejecución</b>: lee {@code os.name} una vez en el
 *       constructor y elige el prefijo de shell nativo (cmd.exe en Windows, bash en Unix).</li>
 *   <li><b>Dos hilos anónimos separados</b>: uno drena {@code stdout} y otro {@code stderr}.
 *       Ejecutarlos en series provocaría deadlock cuando el buffer del Runtime se llene.</li>
 *   <li><b>Sin fugas de memoria</b>: ambos readers se cierran dentro de bloques try-with-resources
 *       dentro de sus propios hilos; el proceso se espera con {@code waitFor()} solo después de
 *       que ambos hilos hayan terminado de drenar.</li>
 * </ul>
 */
public class ProcessExecutor {

    private final boolean isWindows;

    public ProcessExecutor() {
        this.isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    // -------------------------------------------------------------------------
    // API pública
    // -------------------------------------------------------------------------

    /**
     * Ejecuta un {@link CommandEntry} en el shell nativo del SO.
     * Llama a {@code onOutput} por cada línea producida (stdout + stderr se distinguen
     * mediante el prefijo {@code [ERR] } en las líneas de error).
     *
     * @param entry     El par (label, command) a ejecutar.
     * @param onOutput  Callback invocado en los hilos de drenado — siempre marshal vía
     *                  {@code Platform.runLater()} antes de tocar la UI.
     * @return Exit code del proceso (0 = éxito).
     * @throws IOException          Si el proceso no pudo iniciarse.
     * @throws InterruptedException Si el hilo actual es interrumpido.
     */
    public int execute(CommandEntry entry, Consumer<String> onOutput, Consumer<Process> onProcessStart)
            throws IOException, InterruptedException {

        List<String> command = buildCommand(entry.command());
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(false); // mantenemos streams separados intencionalmente
        pb.environment().put("TERM", "dumb"); // evita secuencias ANSI que rompan el log

        Process process = pb.start();
        if (onProcessStart != null) {
            onProcessStart.accept(process);
        }

        Thread stdoutThread = streamOutput(
                new BufferedReader(new InputStreamReader(process.getInputStream())),
                line -> onOutput.accept(line),
                process
        );
        Thread stderrThread = streamOutput(
                new BufferedReader(new InputStreamReader(process.getErrorStream())),
                line -> onOutput.accept("[ERR] " + line),
                process
        );

        stdoutThread.start();
        stderrThread.start();

        // Esperamos que los hilos de drenado terminen antes de leer el exit code
        // para evitar que waitFor() cierre el stream antes que el lector lo consuma.
        stdoutThread.join();
        stderrThread.join();

        return process.waitFor();
    }

    // -------------------------------------------------------------------------
    // T-020a — buildCommand
    // -------------------------------------------------------------------------

    /**
     * Construye la lista de tokens del shell nativo según el OS detectado.
     *
     * @param rawCommand Comando crudo a ejecutar (ej: {@code "mvn clean install"}).
     * @return Lista lista para pasar a {@link ProcessBuilder#ProcessBuilder(List)}.
     */
    List<String> buildCommand(String rawCommand) {
        if (isWindows) {
            return List.of("cmd.exe", "/c", rawCommand);
        } else {
            return List.of("bash", "-c", rawCommand);
        }
    }

    // -------------------------------------------------------------------------
    // T-020b — streamOutput
    // -------------------------------------------------------------------------

    /**
     * Crea (sin iniciar) un hilo que drena un {@link BufferedReader} línea a línea
     * y envía cada línea al callback {@code onLine}.
     *
     * <p>El hilo es <em>daemon</em> para que no bloquee la JVM si la aplicación
     * se cierra inesperadamente.
     *
     * @param reader  Stream a drenar (stdout o stderr del proceso).
     * @param onLine  Callback por cada línea leída.
     * @param process Proceso padre, usado para detener el drenado si el proceso muere.
     * @return El hilo creado (aún no iniciado).
     */
    Thread streamOutput(BufferedReader reader, Consumer<String> onLine, Process process) {
        Thread thread = new Thread(() -> {
            try (reader) {
                String line;
                while ((line = reader.readLine()) != null) {
                    onLine.accept(line);
                }
            } catch (IOException e) {
                // Solo logueamos si el proceso sigue vivo (stream cerrado al terminar es normal)
                if (process.isAlive()) {
                    onLine.accept("[ERR] IOException al leer stream: " + e.getMessage());
                }
            }
        });
        thread.setDaemon(true);
        return thread;
    }
}
