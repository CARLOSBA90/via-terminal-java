package com.viaterminaldaemon.model;

import java.util.List;

/**
 * Subcategoría de comandos agrupada bajo un identificador único.
 *
 * @param id   Identificador técnico de la tarea (ej: "build_backend").
 * @param name Nombre legible para mostrar en la UI (ej: "Build Backend").
 * @param play Lista de comandos que se ejecutan al pulsar ▶ Play.
 * @param stop Lista de comandos que se ejecutan al pulsar ■ Stop.
 */
public record TaskConfig(String id, String name, List<CommandEntry> play, List<CommandEntry> stop) {}
