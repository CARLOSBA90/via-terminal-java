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
 * Gestiona el display de logs aislados.
 */
public class TerminalController {

    // ── Campos FXML ───────────────────────────────────────────────────────

    @FXML private Label lblTerminalStateDot;

    @FXML private Label lblTerminalTitle;

    @FXML private TextArea txtLogs;

    @FXML private javafx.scene.control.Button btnStopTerminal;
    @FXML private javafx.scene.layout.HBox titleBar;

    private Runnable onStopAction;

    private Stage stage;
    private double xOffset = 0;
    private double yOffset = 0;

    // ── Lifecycle ─────────────────────────────────────────────────────────

    @FXML
    public void initialize() {
        txtLogs.setEditable(false);
        txtLogs.setWrapText(false);

        if (btnStopTerminal != null) {
            btnStopTerminal.managedProperty().bind(btnStopTerminal.visibleProperty());
        }

        if (titleBar != null) {
            titleBar.setOnMousePressed(event -> {
                xOffset = event.getSceneX();
                yOffset = event.getSceneY();
            });
            titleBar.setOnMouseDragged(event -> {
                if (titleBar.getScene() != null && titleBar.getScene().getWindow() != null) {
                    Stage s = (Stage) titleBar.getScene().getWindow();
                    s.setX(event.getScreenX() - xOffset);
                    s.setY(event.getScreenY() - yOffset);
                }
            });
        }
    }

    public void setStage(Stage stage) {
        this.stage = stage;
    }

    public Stage getStage() {
        return stage;
    }

    public void setTaskTitle(String title) {
        lblTerminalTitle.setText("TERMINAL: " + title.toUpperCase());
    }

    public void appendLog(String line) {
        txtLogs.appendText(line + "\n");
        txtLogs.setScrollTop(Double.MAX_VALUE);
    }

    public void setStateDotColor(String cssHexColor) {
        lblTerminalStateDot.setStyle("-fx-text-fill: " + cssHexColor + ";");
    }

    public void setOnStopAction(Runnable onStopAction) {
        this.onStopAction = onStopAction;
    }

    public void setStopButtonVisible(boolean visible) {
        if (btnStopTerminal != null) {
            btnStopTerminal.setVisible(visible);
        }
    }

    @FXML
    private void onCloseClicked() {
        Stage s = (Stage) txtLogs.getScene().getWindow();
        s.close();
    }

    @FXML
    private void onStopTerminalClicked() {
        if (onStopAction != null) {
            onStopAction.run();
            appendLog("\n [SISTEMA] -> Cancelación solicitada por el usuario desde Terminal...\n");
        }
    }

    @FXML
    private void onClearLogsClicked() {
        txtLogs.clear();
    }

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
                System.err.println("[TerminalController] Error al guardar log: " + e.getMessage());
            }
        }
    }
}
