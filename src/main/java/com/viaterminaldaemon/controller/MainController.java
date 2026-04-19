package com.viaterminaldaemon.controller;

import com.viaterminaldaemon.model.AppState;
import com.viaterminaldaemon.model.CommandConfig;
import com.viaterminaldaemon.model.TaskConfig;
import com.viaterminaldaemon.service.CommandService;
import com.viaterminaldaemon.service.ConfigService;
import com.viaterminaldaemon.service.LogExporter;
import com.viaterminaldaemon.service.ProcessExecutor;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * MainController — Controlador del layout principal {@code main-view.fxml}.
 * Gestiona la carga de tareas, UI principal y delegación de acciones.
 */
public class MainController {

    // ── Nodos UI Inyectados ──
    @FXML private Label lblWorkingDir;
    @FXML private Label lblTaskCount;
    @FXML private VBox tasksContainer;
    @FXML private HBox titleBar;

    // ── Estado ──
    private double xOffset = 0;
    private double yOffset = 0;

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    /** Config cargada desde commands.json. */
    private CommandConfig config;

    /** Instancia retenida del ConfigService para poder llamar save() luego. */
    private ConfigService configService;

    private final AtomicBoolean isAnyRunning = new AtomicBoolean(false);
    private final List<Button> allPlayButtons = new ArrayList<>();
    private final List<Button> allStopButtons = new ArrayList<>();
    private final Map<String, List<String>> logBuffers = new HashMap<>(); // buffers de logs por id
    private final Map<String, CommandService> services = new HashMap<>(); // backend service por id
    private final Map<String, TerminalController> openTerminals = new HashMap<>(); // modal activo por id

    @FXML
    public void initialize() {
        configService = new ConfigService();
        try {
            config = configService.load();
        } catch (IOException e) {
            showConfigErrorAlert(e.getMessage());
            lblWorkingDir.setText("ERROR — ver alert");
            lblTaskCount.setText("0 / 10");
            return;
        }

        lblWorkingDir.setText(config.workingDirectory());

        List<TaskConfig> tasks = config.tasks();
        int count = Math.min(tasks.size(), 10);
        lblTaskCount.setText(count + " / 10");

        if (titleBar != null) {
            titleBar.setOnMousePressed(event -> {
                xOffset = event.getSceneX();
                yOffset = event.getSceneY();
            });
            titleBar.setOnMouseDragged(event -> {
                Stage stage = (Stage) titleBar.getScene().getWindow();
                stage.setX(event.getScreenX() - xOffset);
                stage.setY(event.getScreenY() - yOffset);
            });
        }

        renderTasks(config);
    }

    @FXML
    private void onCloseWindow() {
        System.exit(0);
    }

    @FXML
    private void onMinimizeWindow() {
        if (titleBar != null && titleBar.getScene() != null) {
            Stage stage = (Stage) titleBar.getScene().getWindow();
            stage.setIconified(true);
        }
    }

    /** Renderiza dinámicamente las filas de la interfaz principal basándose en la configuración. */
    private void renderTasks(CommandConfig data) {
        tasksContainer.getChildren().clear();
        allPlayButtons.clear();
        allStopButtons.clear();
        services.clear();
        logBuffers.clear();
        openTerminals.clear();

        List<TaskConfig> tasks = data.tasks();
        int limit = Math.min(tasks.size(), 10);

        for (int i = 0; i < limit; i++) {
            TaskConfig task = tasks.get(i);

            // Inicializar log buffer aislado para esta tarea
            logBuffers.put(task.id(), new ArrayList<>());

            // ── Status badge ──────────────────────────────────────────────
            Label statusBadge = new Label("◌  IDLE");
            statusBadge.getStyleClass().addAll("status-badge", "status-badge-idle");

            // ── Nombre de la tarea ────────────────────────────────────────
            Label taskName = new Label(task.name().toUpperCase());
            taskName.getStyleClass().add("task-name");
            taskName.setMinWidth(160);

            // ── Spacer ────────────────────────────────────────────────────
            Region spacer = new Region();
            HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);

            // ── Botón PLAY ────────────────────────────────────────────────
            Button playBtn = new Button("▶  PLAY");
            playBtn.getStyleClass().add("btn-play");
            allPlayButtons.add(playBtn);

            // ── Botón STOP ────────────────────────────────────────────────
            Button stopBtn = new Button("■  STOP");
            stopBtn.getStyleClass().add("btn-stop");
            stopBtn.setDisable(true);
            allStopButtons.add(stopBtn);

            // ── Botón TERMINAL (lupa de logs) ─────────────────────────────
            Button terminalBtn = new Button("👁");
            terminalBtn.getStyleClass().add("btn-icon");
            terminalBtn.setId("btn-terminal-" + task.id());

            // ── Botón GUARDAR LOG ─────────────────────────────────────────
            Button saveLogBtn = new Button("💾");
            saveLogBtn.getStyleClass().add("btn-icon");
            saveLogBtn.setId("btn-save-" + task.id());

            // ── T-070: Botón EDITAR ───────────────────────────────────────
            Button editBtn = new Button("⚙");
            editBtn.getStyleClass().add("btn-icon");
            editBtn.setId("btn-edit-" + task.id());

            // ── T-070: Botón ELIMINAR ─────────────────────────────────────
            Button deleteBtn = new Button("🗑");
            deleteBtn.getStyleClass().addAll("btn-icon", "btn-icon-danger");
            deleteBtn.setId("btn-delete-" + task.id());

            // Fila UI
            HBox row = new HBox(10, statusBadge, taskName, spacer,
                    playBtn, stopBtn, terminalBtn, saveLogBtn, editBtn, deleteBtn);
            row.getStyleClass().add("task-row");
            row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

            // Setup servicio local y callbacks
            CommandService service = buildService(task, statusBadge, playBtn, stopBtn);
            services.put(task.id(), service);

            wirePlayStop(task, service, playBtn, stopBtn);
            wireTerminalButton(task, terminalBtn, stopBtn);
            wireSaveLogButton(task, saveLogBtn);

            // T-070 — Handler del botón EDITAR
            editBtn.setOnAction(e -> openEditorModal(task, false));

            // T-070 — Handler del botón ELIMINAR
            deleteBtn.setOnAction(e -> onDeleteTask(task));

            tasksContainer.getChildren().add(row);
        }

        // Actualizar contador de tareas
        lblTaskCount.setText(limit + " / 10");
    }

    /** Construye el servicio que gestionará los procesos del lado backend y actualizará UI mediante callbacks. */
    private CommandService buildService(TaskConfig task,
                                        Label statusBadge,
                                        Button playBtn,
                                        Button stopBtn) {
        ProcessExecutor executor = new ProcessExecutor();
        return new CommandService(
                executor,
                line -> {
                    // T-051 — prefixar timestamp
                    String timestamped = "[" + LocalTime.now().format(TIME_FMT) + "] " + line;

                    // T-042a — log va al buffer in-memory aislado de esta tarea
                    logBuffers.get(task.id()).add(timestamped);

                    // Si el modal de esta tarea está abierto, enviar en tiempo real
                    TerminalController tc = openTerminals.get(task.id());
                    if (tc != null) {
                        Platform.runLater(() -> tc.appendLog(timestamped));
                    }
                },
                state -> updateTaskState(state, statusBadge, playBtn, stopBtn, task)
        );
    }

    /**
     * Registra los handlers de los botones PLAY y STOP para una tarea.
     */
    private void wirePlayStop(TaskConfig task, CommandService service,
                              Button playBtn, Button stopBtn) {
        playBtn.setOnAction(e -> {
            // T-09x: Pequeño timeout antes de ejecutar la tarea real (UX)
            setAllPlayButtonsDisabled(true);
            playBtn.setText("⏳"); // Indicador visual temporal
            javafx.animation.PauseTransition delay = new javafx.animation.PauseTransition(javafx.util.Duration.millis(400));
            delay.setOnFinished(ev -> {
                playBtn.setText("▶  PLAY");
                service.executePlay(task);
            });
            delay.play();
        });
        stopBtn.setOnAction(e -> service.executeStop(task));
    }

    /** Vincula el botón terminal para abrir un nuevo modal con log streaming. */
    private void wireTerminalButton(TaskConfig task, Button terminalBtn, Button stopBtn) {
        terminalBtn.setOnAction(e -> {
            // Evitar doble apertura
            if (openTerminals.containsKey(task.id())) {
                Stage existing = openTerminals.get(task.id()).getStage();
                if (existing != null && existing.isShowing()) {
                    existing.toFront();
                    return;
                }
            }

            try {
                FXMLLoader loader = new FXMLLoader(
                        getClass().getResource("/com/viaterminaldaemon/terminal-view.fxml")
                );
                javafx.scene.Parent root = loader.load();
                TerminalController tc = loader.getController();

                // Configurar el modal con los datos de la tarea
                tc.setTaskTitle(task.name());

                // T-081: Inyectar la callback de STOP
                CommandService service = services.get(task.id());
                if (service != null) {
                    tc.setOnStopAction(() -> service.executeStop(task));
                }

                // Envío pre-carga de logs almacenados temporalmente
                List<String> buffer = logBuffers.get(task.id());
                if (buffer != null) {
                    buffer.forEach(tc::appendLog);
                }

                tc.setStopButtonVisible(!stopBtn.isDisabled());

                // Registrar controller como receptor de logs en vivo
                openTerminals.put(task.id(), tc);

                Stage modalStage = new Stage();
                modalStage.initStyle(javafx.stage.StageStyle.UNDECORATED);
                modalStage.setTitle("TERMINAL: " + task.name().toUpperCase());
                modalStage.setScene(new Scene(root));
                modalStage.setMinWidth(640);
                modalStage.setMinHeight(400);

                // Almacenar referencia al stage en el controller para re-enfoque
                tc.setStage(modalStage);

                // Al cerrar el modal, eliminar del mapa de activos
                modalStage.setOnHidden(ev -> openTerminals.remove(task.id()));

                modalStage.show();

            } catch (IOException ex) {
                System.err.println("[MainController] No se pudo abrir terminal-view.fxml: " + ex.getMessage());
            }
        });
    }

    /** Guarda los logs de la tarea seleccionada en un archivo de texto. */
    private void wireSaveLogButton(TaskConfig task, Button saveLogBtn) {
        saveLogBtn.setOnAction(e -> {
            List<String> buffer = logBuffers.getOrDefault(task.id(), List.of());
            try {
                String path = LogExporter.export(task.id(), buffer);
                System.out.printf("[MainController] Log guardado en: %s%n", path);
            } catch (IOException ex) {
                System.err.println("[MainController] Error al guardar log: " + ex.getMessage());
            }
        });
    }

    /** Actualiza visualmente el estado, incluyendo bloqueo total de UI a nivel de fila y dot status de modal. */
    private void updateTaskState(AppState state, Label statusBadge,
                                  Button playBtn, Button stopBtn, TaskConfig task) {
        // Limpiar estilos anteriores
        statusBadge.getStyleClass().removeAll(
                "status-badge-idle", "status-badge-running",
                "status-badge-done", "status-badge-error"
        );

        switch (state) {
            case IDLE -> {
                statusBadge.setText("◌  IDLE");
                statusBadge.getStyleClass().add("status-badge-idle");
                isAnyRunning.compareAndSet(true, false);
                setAllPlayButtonsDisabled(false);
                stopBtn.setDisable(true);
                updateTerminalDot(task.id(), "#505050", false);
            }
            case RUNNING -> {
                statusBadge.setText("●  RUNNING");
                statusBadge.getStyleClass().add("status-badge-running");
                isAnyRunning.set(true);
                setAllPlayButtonsDisabled(true);
                stopBtn.setDisable(false);
                updateTerminalDot(task.id(), "#00b0ff", true);
            }
            case DONE -> {
                statusBadge.setText("✓  DONE");
                statusBadge.getStyleClass().add("status-badge-done");
                isAnyRunning.compareAndSet(true, false);
                setAllPlayButtonsDisabled(false);
                stopBtn.setDisable(true);
                updateTerminalDot(task.id(), "#00ffcc", false); // T-060: Kali cyan
            }
            case ERROR -> {
                statusBadge.setText("✗  ERROR");
                statusBadge.getStyleClass().add("status-badge-error");
                isAnyRunning.compareAndSet(true, false);
                setAllPlayButtonsDisabled(false);
                stopBtn.setDisable(true);
                updateTerminalDot(task.id(), "#ff2e55", false); // T-060: Kali red
            }
        }
    }

    /** Establece el estado disabled en TODOS los botones PLAY de la UI (GAP-2 fix). */
    private void setAllPlayButtonsDisabled(boolean disabled) {
        allPlayButtons.forEach(btn -> btn.setDisable(disabled));
    }

    /** Actualiza el dot de color del modal de terminal y visibilidad del STOP (T-082) si está abierto. */
    private void updateTerminalDot(String taskId, String cssColor, boolean isRunning) {
        TerminalController tc = openTerminals.get(taskId);
        if (tc != null) {
            tc.setStateDotColor(cssColor);
            tc.setStopButtonVisible(isRunning);
        }
    }

    /** Muestra un popup de alerta nativo de JavaFX notificando de error general de importacion JSON. */
    private void showConfigErrorAlert(String detail) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error de Configuración");
        alert.setHeaderText("No se pudo cargar commands.json");
        alert.setContentText(
                "El archivo de configuración contiene un error o no se puede leer.\n\n" +
                "Detalle: " + detail + "\n\n" +
                "Revisá la sintaxis JSON y reiniciá la aplicación."
        );
        alert.showAndWait();
    }

    /** Permite la elección de ruta actual del sistema seleccionando un directorio del PC. */
    @FXML
    private void onChangeDirClicked() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Seleccionar directorio de trabajo");

        String currentDir = (config != null) ? config.workingDirectory() : System.getProperty("user.dir");
        File initialDir = new File(currentDir);
        if (initialDir.exists()) {
            chooser.setInitialDirectory(initialDir);
        }

        Window owner = lblWorkingDir.getScene().getWindow();
        File selected = chooser.showDialog(owner);

        if (selected != null) {
            lblWorkingDir.setText(selected.getAbsolutePath());
        }
    }

    // ── T-071: Handler del botón NUEVA TAREA ─────────────────────────────

    /**
     * Abre el modal del editor en modo creación.
     */
    @FXML
    private void onNewTaskClicked() {
        openEditorModal(null, true);
    }

    /** Presenta la ventana modal permitiendo registrar una tarea o modificar una ya existente. */
    private void openEditorModal(TaskConfig task, boolean isCreate) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/com/viaterminaldaemon/command-editor-view.fxml")
            );
            javafx.scene.Parent root = loader.load();
            CommandEditorController editor = loader.getController();

            if (isCreate) {
                editor.initForCreate(this::onSaveTask);
            } else {
                editor.initForEdit(task, this::onSaveTask);
            }

            Stage editorStage = new Stage();
            editorStage.initStyle(javafx.stage.StageStyle.UNDECORATED);
            editorStage.setTitle(isCreate ? "Nueva Tarea" : "Editar: " + task.name());
            editorStage.initModality(Modality.APPLICATION_MODAL);
            editorStage.setScene(new Scene(root));
            editorStage.setResizable(false);
            editor.setStage(editorStage);
            editorStage.showAndWait();

        } catch (IOException ex) {
            System.err.println("[MainController] No se pudo abrir command-editor-view.fxml: " + ex.getMessage());
        }
    }

    /** Persiste dinámicamente y vuelve a dibujar el tree con la actualización. */
    private void onSaveTask(TaskConfig saved) {
        List<TaskConfig> tasks = new ArrayList<>(config.tasks());

        // Buscar si existe una tarea con el mismo ID (edición) o insertar (creación)
        boolean found = false;
        for (int i = 0; i < tasks.size(); i++) {
            if (tasks.get(i).id().equals(saved.id())) {
                tasks.set(i, saved);
                found = true;
                break;
            }
        }
        if (!found) {
            tasks.add(saved);
        }

        CommandConfig updated = new CommandConfig(config.workingDirectory(), tasks);
        try {
            configService.save(updated);
            config = updated;
        } catch (IOException ex) {
            System.err.println("[MainController] Error al guardar commands.json: " + ex.getMessage());
        }

        // Re-renderizar la UI con la config actualizada
        renderTasks(config);
    }

    /** Elimina una tarea directamente disparando un confirmation dialog. */
    private void onDeleteTask(TaskConfig task) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Eliminar Tarea");
        confirm.setHeaderText("¿Eliminar \"" + task.name() + "\"?");
        confirm.setContentText("Esta acción no se puede deshacer. La tarea se eliminará de commands.json.");

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            List<TaskConfig> tasks = new ArrayList<>(config.tasks());
            tasks.removeIf(t -> t.id().equals(task.id()));

            CommandConfig updated = new CommandConfig(config.workingDirectory(), tasks);
            try {
                configService.save(updated);
                config = updated;
            } catch (IOException ex) {
                System.err.println("[MainController] Error al eliminar tarea: " + ex.getMessage());
            }

            renderTasks(config);
        }
    }
}
