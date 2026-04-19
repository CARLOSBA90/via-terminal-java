package com.viaterminaldaemon.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * TerminalController — Controlador del modal {@code terminal-view.fxml}.
 *
 * <h3>Sprint 3 — Stub</h3>
 * Esta versión conecta los campos FXML y provee los handlers de eventos básicos
 * (cerrar, limpiar, guardar log). En Sprint 4, {@link MainController} instanciará
 * este controller vía FXMLLoader y lo configurará con la tarea activa.
 *
 * <h3>API pública (usada desde MainController en Sprint 4)</h3>
 * <ul>
 *   <li>{@link #setTaskTitle(String)} — nombre de la tarea en el title bar.</li>
 *   <li>{@link #appendLog(String)} — añade una línea al TextArea (thread-safe via Platform.runLater).</li>
 *   <li>{@link #setStateDotColor(String)} — actualiza el dot de estado.</li>
 * </ul>
 */
public class TerminalController {

    // ── Campos FXML ───────────────────────────────────────────────────────

    /** Dot cuadrado de estado (■) — color cambia según AppState. */
    @FXML
    private Label lblTerminalStateDot;

    /** Label con el nombre de la tarea. */
    @FXML
    private Label lblTerminalTitle;

    /** Área de logs — read-only, monoespaciada, estética matrix. */
    @FXML
    private TextArea txtLogs;

    /**
     * Referencia al Stage que contiene este modal.
     * Inyectada por {@link MainController} tras crear el Stage para permitir
     * re-enfoque y detección de estado abierto/cerrado.
     */
    private Stage stage;

    // ── Lifecycle ─────────────────────────────────────────────────────────

    @FXML
    public void initialize() {
        // El TextArea es siempre no editable — doble seguro además del FXML
        txtLogs.setEditable(false);
        txtLogs.setWrapText(false);
    }

    // ── Stage management ──────────────────────────────────────────────────

    /**
     * Almacena la referencia al {@link Stage} de este modal.
     * Llamado por {@link MainController} justo antes de {@code stage.show()}.
     *
     * @param stage El Stage que contiene este modal.
     */
    public void setStage(Stage stage) {
        this.stage = stage;
    }

    /**
     * Retorna el {@link Stage} de este modal (puede ser {@code null} si aún
     * no fue inyectado).
     *
     * @return El Stage del modal.
     */
    public Stage getStage() {
        return stage;
    }

    // ── API pública (invocada desde MainController) ───────────────────────

    /**
     * Establece el título del modal (nombre de la tarea).
     *
     * @param title Nombre de la tarea (ej: "Backend Service").
     */
    public void setTaskTitle(String title) {
        lblTerminalTitle.setText("TERMINAL: " + title.toUpperCase());
    }

    /**
     * Añade una línea al área de logs.
     * Debe llamarse desde el FX Application Thread (o via {@code Platform.runLater()}).
     *
     * @param line Línea de log a añadir.
     */
    public void appendLog(String line) {
        txtLogs.appendText(line + "\n");
        // Auto-scroll al final
        txtLogs.setScrollTop(Double.MAX_VALUE);
    }

    /**
     * Actualiza el color del dot de estado según el {@code AppState} string.
     *
     * @param cssHexColor Color hexadecimal (ej: {@code "#00e676"}).
     */
    public void setStateDotColor(String cssHexColor) {
        lblTerminalStateDot.setStyle("-fx-text-fill: " + cssHexColor + ";");
    }

    // ── Handlers de eventos ───────────────────────────────────────────────

    /** Cierra el Stage del modal. */
    @FXML
    private void onCloseClicked() {
        Stage stage = (Stage) txtLogs.getScene().getWindow();
        stage.close();
    }

    /** Limpia el área de logs. */
    @FXML
    private void onClearLogsClicked() {
        txtLogs.clear();
    }

    /**
     * Abre un FileChooser para guardar el contenido del TextArea como {@code .txt}.
     * El nombre de archivo sugerido incluye timestamp para unicidad.
     */
    @FXML
    private void onSaveLogClicked() {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String suggestedName = "via-terminal-log_" + timestamp + ".txt";

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Guardar log");
        chooser.setInitialFileName(suggestedName);
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Archivo de texto", "*.txt")
        );

        Window owner = txtLogs.getScene().getWindow();
        File file = chooser.showSaveDialog(owner);

        if (file != null) {
            try {
                Files.writeString(file.toPath(), txtLogs.getText());
            } catch (IOException e) {
                // En Sprint 4 se conectará con el sistema de logging de la UI
                System.err.println("[TerminalController] Error al guardar log: " + e.getMessage());
            }
        }
    }
}
