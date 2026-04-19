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
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * MainController — Controlador del layout principal {@code main-view.fxml}.
 *
 * <h3>Sprint 4 — Integración completa</h3>
 * <ul>
 *   <li>Carga {@code commands.json} vía {@link ConfigService} en {@code initialize()}.</li>
 *   <li>Genera dinámicamente filas de tarea en {@code tasksContainer} vía {@link #renderTasks}.</li>
 *   <li>Orquesta PLAY/STOP por tarea con {@link CommandService} (una instancia por tarea).</li>
 *   <li>Abre el modal {@code terminal-view.fxml} con los logs aislados de cada tarea.</li>
 *   <li>Guarda logs via {@link LogExporter} (NIO, fichero con timestamp).</li>
 * </ul>
 *
 * <h3>Aislamiento de logs (T-042a)</h3>
 * Cada tarea mantiene su propia {@code List<String>} en memoria. El {@link CommandService}
 * de esa tarea escribe en ella. Si el modal de esa tarea está abierto, también hace
 * {@code appendText} en tiempo real.
 */
public class MainController {

    // ── Campos inyectados por FXMLLoader ──────────────────────────────────

    /** Label que muestra el directorio de trabajo activo. */
    @FXML
    private Label lblWorkingDir;

    /** Label que muestra el contador de tareas (ej: "3 / 10"). */
    @FXML
    private Label lblTaskCount;

    /** Contenedor VBox donde se inyectan dinámicamente las filas de tarea. */
    @FXML
    private VBox tasksContainer;

    // ── Estado interno ────────────────────────────────────────────────────

    /** Config cargada desde commands.json. */
    private CommandConfig config;

    /**
     * Mapa tarea.id → log buffer en memoria.
     * Aislamiento total: cada tarea tiene su propia lista de strings.
     */
    private final Map<String, List<String>> logBuffers = new HashMap<>();

    /**
     * Mapa tarea.id → {@link CommandService}.
     * Una instancia de service por tarea para que sus callbacks no se mezclen.
     */
    private final Map<String, CommandService> services = new HashMap<>();

    /**
     * Mapa tarea.id → {@link TerminalController} activo (si el modal está abierto).
     * {@code null} si el modal no está visible actualmente.
     */
    private final Map<String, TerminalController> openTerminals = new HashMap<>();

    // ── Lifecycle ─────────────────────────────────────────────────────────

    /**
     * Llamado automáticamente por FXMLLoader después de inyectar los campos {@code @FXML}.
     * Carga la config y renderiza todas las filas de tarea.
     */
    @FXML
    public void initialize() {
        try {
            config = new ConfigService().load();
        } catch (IOException e) {
            lblWorkingDir.setText("[ERROR CARGANDO CONFIG: " + e.getMessage() + "]");
            lblTaskCount.setText("0 / 10");
            return;
        }

        lblWorkingDir.setText(config.workingDirectory());

        List<TaskConfig> tasks = config.tasks();
        int count = Math.min(tasks.size(), 10); // Máx 10 tareas según spec
        lblTaskCount.setText(count + " / 10");

        renderTasks(config);
    }

    // ── T-041a — renderTasks ──────────────────────────────────────────────

    /**
     * Recorre las tareas de la config (máx 10) y construye fila por fila en el
     * {@code tasksContainer}: estado badge + nombre + botones PLAY / STOP / TERMINAL / GUARDAR LOG.
     *
     * @param data El {@link CommandConfig} maestro cargado desde disco.
     */
    private void renderTasks(CommandConfig data) {
        tasksContainer.getChildren().clear();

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

            // ── Botón STOP ────────────────────────────────────────────────
            Button stopBtn = new Button("■  STOP");
            stopBtn.getStyleClass().add("btn-stop");
            stopBtn.setDisable(true); // Inicia deshabilitado (en IDLE no hay nada que detener)

            // ── Botón TERMINAL (lupa de logs) ─────────────────────────────
            Button terminalBtn = new Button("👁");
            terminalBtn.getStyleClass().add("btn-icon");
            terminalBtn.setId("btn-terminal-" + task.id());

            // ── Botón GUARDAR LOG ─────────────────────────────────────────
            Button saveLogBtn = new Button("💾");
            saveLogBtn.getStyleClass().add("btn-icon");
            saveLogBtn.setId("btn-save-" + task.id());

            // ── Fila HBox ─────────────────────────────────────────────────
            HBox row = new HBox(12, statusBadge, taskName, spacer, playBtn, stopBtn, terminalBtn, saveLogBtn);
            row.getStyleClass().add("task-row");
            row.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

            // ── Crear CommandService con callbacks aislados hacia ESTA tarea ─
            CommandService service = buildService(task, statusBadge, playBtn, stopBtn);
            services.put(task.id(), service);

            // T-041b — Event Handlers de ejecución
            wirePlayStop(task, service, playBtn, stopBtn);

            // T-041c — Event Handler terminal modal
            wireTerminalButton(task, terminalBtn);

            // T-041c — Event Handler guardar log
            wireSaveLogButton(task, saveLogBtn);

            tasksContainer.getChildren().add(row);
        }
    }

    // ── T-041b — Event Handlers Ejecución ────────────────────────────────

    /**
     * Construye el {@link CommandService} de una tarea, conectando sus callbacks de
     * log y estado a la lista aislada en memoria y al badge de estado visual.
     */
    private CommandService buildService(TaskConfig task,
                                        Label statusBadge,
                                        Button playBtn,
                                        Button stopBtn) {
        ProcessExecutor executor = new ProcessExecutor();
        return new CommandService(
                executor,
                line -> {
                    // T-042a — log va al buffer in-memory aislado de esta tarea
                    logBuffers.get(task.id()).add(line);

                    // Si el modal de esta tarea está abierto, enviar en tiempo real
                    TerminalController tc = openTerminals.get(task.id());
                    if (tc != null) {
                        Platform.runLater(() -> tc.appendLog(line));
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
        playBtn.setOnAction(e -> service.executePlay(task));
        stopBtn.setOnAction(e -> service.executeStop(task));
    }

    // ── T-041c — Event Handler: modal TERMINAL ────────────────────────────

    /**
     * Abre (o re-enfoca) el modal {@code terminal-view.fxml} para la tarea indicada.
     * Inyecta el historial de logs existente y registra el controller activo para streaming en vivo.
     */
    private void wireTerminalButton(TaskConfig task, Button terminalBtn) {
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

                // Inyectar historial de logs existente
                List<String> buffer = logBuffers.get(task.id());
                if (buffer != null) {
                    buffer.forEach(tc::appendLog);
                }

                // Registrar controller como receptor de logs en vivo
                openTerminals.put(task.id(), tc);

                // Estado actual del badge (sincronizar dot del modal)
                CommandService svc = services.get(task.id());

                Stage modalStage = new Stage();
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

    // ── T-041c / T-042b — Event Handler: guardar log ─────────────────────

    /**
     * Persiste el log buffer de la tarea en un fichero {@code .txt} con timestamp
     * usando {@link LogExporter} (NIO).
     */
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

    // ── T-041d — updateTaskState ──────────────────────────────────────────

    /**
     * Sincroniza el estado visual de una fila de tarea:
     * <ul>
     *   <li>Actualiza texto y clase CSS del status badge.</li>
     *   <li>Deshabilita PLAY cuando corre; deshabilita STOP cuando está parado.</li>
     *   <li>Actualiza el dot del modal de terminal si está abierto.</li>
     * </ul>
     * Siempre se llama desde el FX Application Thread (garantizado por {@code uiDispatcher}).
     *
     * @param state       Nuevo estado de la tarea.
     * @param statusBadge Label del badge de estado en la fila.
     * @param playBtn     Botón ▶ PLAY de la fila.
     * @param stopBtn     Botón ■ STOP de la fila.
     * @param task        La tarea (para actualizar el terminal abierto, si existe).
     */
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
                playBtn.setDisable(false);
                stopBtn.setDisable(true);
                updateTerminalDot(task.id(), "#505050");
            }
            case RUNNING -> {
                statusBadge.setText("●  RUNNING");
                statusBadge.getStyleClass().add("status-badge-running");
                playBtn.setDisable(true);
                stopBtn.setDisable(false);
                updateTerminalDot(task.id(), "#00b0ff");
            }
            case DONE -> {
                statusBadge.setText("✓  DONE");
                statusBadge.getStyleClass().add("status-badge-done");
                playBtn.setDisable(false);
                stopBtn.setDisable(true);
                updateTerminalDot(task.id(), "#00e676");
            }
            case ERROR -> {
                statusBadge.setText("✗  ERROR");
                statusBadge.getStyleClass().add("status-badge-error");
                playBtn.setDisable(false);
                stopBtn.setDisable(true);
                updateTerminalDot(task.id(), "#ff1744");
            }
        }
    }

    /** Actualiza el dot de color del modal de terminal si está abierto. */
    private void updateTerminalDot(String taskId, String cssColor) {
        TerminalController tc = openTerminals.get(taskId);
        if (tc != null) {
            tc.setStateDotColor(cssColor);
        }
    }

    // ── Handler del botón CAMBIAR directorio ──────────────────────────────

    /**
     * Abre un {@link DirectoryChooser} para seleccionar el directorio de trabajo.
     */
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
}
