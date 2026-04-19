package com.viaterminaldaemon.model;

/**
 * Representa una entrada ejecutable: un par (etiqueta legible, comando de shell).
 *
 * @param label   Nombre descriptivo para mostrar en la UI (ej: "Compilar").
 * @param command Comando real que se ejecuta en el shell (ej: "mvn clean install").
 */
public record CommandEntry(String label, String command) {}
