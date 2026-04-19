package com.viaterminaldaemon.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.Window;

import java.io.File;

/**
 * MainController — Controlador del layout principal {@code main-view.fxml}.
 *
 * <h3>Sprint 3 — Stub</h3>
 * Esta versión conecta el FXML con los campos {@code @FXML} para que el layout
 * cargue sin errores. La lógica de negocio (inyección de filas de tarea, integración
 * con {@link com.viaterminaldaemon.service.CommandService}, etc.) se implementa en
 * el Sprint 4 (T-040 → T-044).
 *
 * <h3>Responsabilidades (Sprint 4)</h3>
 * <ul>
 *   <li>Cargar {@code commands.json} vía {@link com.viaterminaldaemon.service.ConfigService}.</li>
 *   <li>Generar dinámicamente filas de tarea en {@code tasksContainer}.</li>
 *   <li>Orquestar PLAY/STOP por tarea vía {@link com.viaterminaldaemon.service.CommandService}.</li>
 *   <li>Abrir el modal {@code terminal-view.fxml} con los logs de cada tarea.</li>
 * </ul>
 */
public class MainController {

    // ── Campos inyectados por FXMLLoader ──────────────────────────────────

    /** Label que muestra el directorio de trabajo activo. */
    @FXML
    private Label lblWorkingDir;

    /** Label que muestra el contador de tareas (ej: "3 tareas"). */
    @FXML
    private Label lblTaskCount;

    /** Contenedor VBox donde se inyectan dinámicamente las filas de tarea. */
    @FXML
    private VBox tasksContainer;

    // ── Lifecycle ─────────────────────────────────────────────────────────

    /**
     * Llamado automáticamente por FXMLLoader después de inyectar los campos {@code @FXML}.
     * En Sprint 4 cargará la config y generará las filas de tarea.
     */
    @FXML
    public void initialize() {
        // Sprint 3 — Placeholder: mostrar mensaje de bienvenida hasta que Sprint 4 inyecte filas
        lblWorkingDir.setText(System.getProperty("user.dir"));
        lblTaskCount.setText("0 tareas");
    }

    // ── Handlers de eventos ───────────────────────────────────────────────

    /**
     * Abre un {@link DirectoryChooser} para seleccionar el directorio de trabajo.
     * En Sprint 4 esto actualizará también la config del {@code ConfigService}.
     */
    @FXML
    private void onChangeDirClicked() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Seleccionar directorio de trabajo");
        chooser.setInitialDirectory(new File(System.getProperty("user.dir")));

        Window owner = lblWorkingDir.getScene().getWindow();
        File selected = chooser.showDialog(owner);

        if (selected != null) {
            lblWorkingDir.setText(selected.getAbsolutePath());
        }
    }
}
