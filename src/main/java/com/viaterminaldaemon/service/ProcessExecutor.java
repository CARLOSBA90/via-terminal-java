package com.viaterminaldaemon.service;

import com.viaterminaldaemon.model.CommandEntry;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.List;
import java.util.function.Consumer;

/**
 * Ejecutor nativo bajo ProcessBuilder para correr comandos de shell.
 */
public class ProcessExecutor {

    private final boolean isWindows;

    public ProcessExecutor() {
        this.isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    // ── API pública ──

    /** Corre un comando y emite sus logs mediante streams separados de stderr/stdout. */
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

    // ── Helpers ──

    /** Prepara la cadena al formato interpretativo default del OS (cmd.exe / bash) */
    List<String> buildCommand(String rawCommand) {
        String sanitizedCommand = rawCommand.trim().replaceAll("\\r\\n|\\n|\\r", " && ");
        if (isWindows) {
            return List.of("cmd.exe", "/c", sanitizedCommand);
        } else {
            return List.of("bash", "-c", sanitizedCommand);
        }
    }



    /** Consumidor generico para hilos de salida out/error del sistema. */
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
