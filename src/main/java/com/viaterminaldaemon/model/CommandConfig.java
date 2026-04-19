package com.viaterminaldaemon.model;

import java.util.List;

/**
 * Mapeo maestro del archivo {@code commands.json}.
 */
public record CommandConfig(String workingDirectory, List<TaskConfig> tasks) {}
