package com.viaterminaldaemon.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Exportador de logs a fichero de texto mediante Java NIO.
 */
public final class LogExporter {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss");

    /** Clase de utilidad — constructor privado. */
    private LogExporter() {}

    /** Dispara la creacion del log y su escritura a disco en formato .txt de manera directa */
    public static String export(String taskId, List<String> buffer) throws IOException {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        String filename = "log-" + taskId + "-" + timestamp + ".txt";
        Path outputPath = Path.of(System.getProperty("user.dir"), filename);

        Files.write(outputPath, buffer);

        return outputPath.toAbsolutePath().toString();
    }
}
