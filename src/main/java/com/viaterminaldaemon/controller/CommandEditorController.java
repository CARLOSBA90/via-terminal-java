package com.viaterminaldaemon.controller;

import com.viaterminaldaemon.model.CommandEntry;
import com.viaterminaldaemon.model.TaskConfig;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * CommandEditorController — Controller del modal {@code command-editor-view.fxml}.
 * Gestiona la creacion y edicion de tareas.
 */
public class CommandEditorController {

    @FXML private Label    lblEditorTitle;
    @FXML private TextField txtTaskId;
    @FXML private TextField txtTaskName;
    @FXML private Label    lblIdHint;
    @FXML private VBox     playCommandsBox;
    @FXML private VBox     stopCommandsBox;
    @FXML private javafx.scene.layout.HBox titleBar;

    private Stage stage;
    private Consumer<TaskConfig> onSave;
    private String originalId;
    
    private double xOffset = 0;
    private double yOffset = 0;

    @FXML
    public void initialize() {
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

    public void initForCreate(Consumer<TaskConfig> onSave) {
        this.onSave = onSave;
        this.originalId = null;
        lblEditorTitle.setText("NUEVA TAREA");
        txtTaskId.setDisable(false);
        addPlayRow("", "");
        addStopRow("", "");
    }

    public void initForEdit(TaskConfig task, Consumer<TaskConfig> onSave) {
        this.onSave = onSave;
        this.originalId = task.id();
        lblEditorTitle.setText("EDITAR: " + task.name().toUpperCase());
        txtTaskId.setText(task.id());
        txtTaskId.setDisable(true);
        lblIdHint.setText("El ID no puede modificarse tras la creación.");
        txtTaskName.setText(task.name());

        task.play().forEach(e -> addPlayRow(e.label(), e.command()));
        if (task.play().isEmpty()) addPlayRow("", "");

        task.stop().forEach(e -> addStopRow(e.label(), e.command()));
        if (task.stop().isEmpty()) addStopRow("", "");
    }

    public void setStage(Stage stage) {
        this.stage = stage;
    }

    @FXML
    private void onAddPlayCommand() {
        addPlayRow("", "");
    }

    @FXML
    private void onAddStopCommand() {
        addStopRow("", "");
    }

    @FXML
    private void onSaveClicked() {
        String id   = txtTaskId.getText().trim();
        String name = txtTaskName.getText().trim();

        if (id.isEmpty()) {
            showValidationError("El ID de tarea no puede estar vacío.");
            return;
        }
        if (!id.matches("[a-zA-Z0-9_\\-]+")) {
            showValidationError("El ID solo puede contener letras, números, guiones y guiones bajos.");
            return;
        }
        if (name.isEmpty()) {
            showValidationError("El nombre visible no puede estar vacío.");
            return;
        }

        List<CommandEntry> playEntries = collectEntries(playCommandsBox);
        List<CommandEntry> stopEntries = collectEntries(stopCommandsBox);

        if (playEntries.isEmpty()) {
            showValidationError("Debe haber al menos un comando PLAY.");
            return;
        }

        TaskConfig result = new TaskConfig(id, name, playEntries, stopEntries);
        onSave.accept(result);
        if (stage != null) stage.close();
    }

    @FXML
    private void onCancelClicked() {
        if (stage != null) stage.close();
    }

    private void addPlayRow(String label, String command) {
        playCommandsBox.getChildren().add(buildCommandRow(label, command, playCommandsBox));
    }

    private void addStopRow(String label, String command) {
        stopCommandsBox.getChildren().add(buildCommandRow(label, command, stopCommandsBox));
    }

    private VBox buildCommandRow(String label, String command, VBox parent) {
        TextField tfLabel = new TextField(label);
        tfLabel.setPromptText("Etiqueta (ej: Compilar)");
        tfLabel.getStyleClass().add("editor-field");
        tfLabel.setPrefWidth(280);

        TextArea tfCommand = new TextArea(command);
        tfCommand.setPromptText("Comando (ej: mvn clean install)");
        tfCommand.getStyleClass().add("editor-field");
        tfCommand.setPrefRowCount(4);
        tfCommand.setWrapText(true);

        Button deleteBtn = new Button("✕");
        deleteBtn.getStyleClass().add("btn-cmd-delete");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox headerRow = new HBox(8, tfLabel, spacer, deleteBtn);
        headerRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        VBox row = new VBox(6, headerRow, tfCommand);
        row.getStyleClass().add("cmd-row");
        row.setUserData(new Object[]{tfLabel, tfCommand});

        deleteBtn.setOnAction(e -> parent.getChildren().remove(row));

        return row;
    }

    private List<CommandEntry> collectEntries(VBox box) {
        List<CommandEntry> result = new ArrayList<>();
        for (var node : box.getChildren()) {
            if (node instanceof VBox rowBox && rowBox.getUserData() != null) {
                Object[] data = (Object[]) rowBox.getUserData();
                TextField labelField  = (TextField) data[0];
                TextArea commandField = (TextArea) data[1];
                String lbl = labelField.getText().trim();
                String cmd = commandField.getText().trim();
                if (!lbl.isEmpty() && !cmd.isEmpty()) {
                    result.add(new CommandEntry(lbl, cmd));
                }
            }
        }
        return result;
    }

    private void showValidationError(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Validación");
        alert.setHeaderText("Datos incompletos o inválidos");
        alert.setContentText(message);
        alert.showAndWait();
    }
}
