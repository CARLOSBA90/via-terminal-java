package com.viaterminaldaemon.model;

/**
 * Representa una entrada ejecutable: un par (etiqueta legible, comando de shell).
 */
public record CommandEntry(String label, String command) {}
