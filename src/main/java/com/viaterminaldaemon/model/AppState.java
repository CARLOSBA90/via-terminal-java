package com.viaterminaldaemon.model;

/**
 * Estado transversal de cada tarea y del badge de la UI.
 * <ul>
 *   <li>IDLE    – sin ejecutar / en espera</li>
 *   <li>RUNNING – proceso activo en curso</li>
 *   <li>DONE    – finalizó con éxito</li>
 *   <li>ERROR   – finalizó con error</li>
 * </ul>
 */
public enum AppState {
    IDLE,
    RUNNING,
    DONE,
    ERROR
}
