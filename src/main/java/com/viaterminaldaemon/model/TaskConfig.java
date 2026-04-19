package com.viaterminaldaemon.model;

import java.util.List;

/**
 * Subcategoría de comandos agrupada bajo un identificador único.
 */
public record TaskConfig(String id, String name, List<CommandEntry> play, List<CommandEntry> stop) {}
