package com.viaterminaldaemon.model;

import java.util.List;

/**
 * Mapeo maestro del archivo {@code commands.json}.
 * Es la raíz del árbol de configuración del daemon.
 *
 * @param workingDirectory Directorio base desde donde se ejecutan todos los comandos.
 * @param tasks            Lista de tareas configuradas por el usuario.
 */
public record CommandConfig(String workingDirectory, List<TaskConfig> tasks) {}
