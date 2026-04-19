package com.viaterminaldaemon.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * T-042b — Exportador de logs a fichero de texto mediante Java NIO.
 *
 * <p>Genera el fichero en el directorio de trabajo actual con el formato:
 * <pre>log-{taskId}-yyyy-MM-dd-HH-mm-ss.txt</pre>
 *
 * <p>Diseño intencional tipo utility class (constructor privado, método estático)
 * ya que no tiene dependencias de estado.
 */
public final class LogExporter {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss");

    /** Clase de utilidad — constructor privado. */
    private LogExporter() {}

    /**
     * Escribe el {@code buffer} de logs al sistema de ficheros con {@link Files#write}.
     *
     * @param taskId Identificador de la tarea (incluido en el nombre de fichero para unicidad).
     * @param buffer Lista de líneas de log a persistir.
     * @return Ruta absoluta del fichero generado (para feedback al usuario en consola).
     * @throws IOException Si ocurre un error de I/O al crear o escribir el fichero.
     */
    public static String export(String taskId, List<String> buffer) throws IOException {
        String timestamp = LocalDateTime.now().format(FORMATTER);
        String filename = "log-" + taskId + "-" + timestamp + ".txt";
        Path outputPath = Path.of(System.getProperty("user.dir"), filename);

        Files.write(outputPath, buffer);

        return outputPath.toAbsolutePath().toString();
    }
}
