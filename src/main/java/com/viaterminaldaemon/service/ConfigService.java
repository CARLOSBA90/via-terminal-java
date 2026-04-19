package com.viaterminaldaemon.service;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.viaterminaldaemon.exception.InvalidConfigException;
import com.viaterminaldaemon.model.CommandConfig;
import com.viaterminaldaemon.model.CommandEntry;
import com.viaterminaldaemon.model.TaskConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Servicio encargado de gestionar el archivo commands.json.
 */
public class ConfigService {

    private static final String CONFIG_FILE_NAME = "commands.json";

    private final Path configPath;
    private final ObjectMapper mapper;

    /** Constructor por defecto (directorio actual). */
    public ConfigService() {
        this(Path.of(System.getProperty("user.dir"), CONFIG_FILE_NAME));
    }

    /** Constructor parametrizado para inyección. */
    public ConfigService(Path configPath) {
        this.configPath = configPath;
        this.mapper = new ObjectMapper();
    }

    /** Carga o inicializa el objeto json de configuracion. */
    public CommandConfig load() throws IOException {
        if (!Files.exists(configPath)) {
            writeDefaultConfig();
        }

        try {
            return mapper.readValue(configPath.toFile(), CommandConfig.class);
        } catch (JsonParseException | JsonMappingException e) {
            throw new InvalidConfigException(
                    "El archivo '" + configPath + "' contiene JSON inválido o malformado.", e);
        }
    }

    /** Sobreescribe commands.json con las ultimas actualizaciones. */
    public void save(CommandConfig config) throws IOException {
        Files.createDirectories(configPath.getParent());
        mapper.writerWithDefaultPrettyPrinter().writeValue(configPath.toFile(), config);
        System.out.printf("[ConfigService] Configuración guardada en: %s%n", configPath);
    }

    // -------------------------------------------------------------------------
    // Helpers privados
    // -------------------------------------------------------------------------

    /** Crea el json por defecto vacio/ejemplo. */
    private void writeDefaultConfig() throws IOException {
        CommandConfig defaultConfig = buildDefaultConfig();
        Files.createDirectories(configPath.getParent());
        mapper.writerWithDefaultPrettyPrinter().writeValue(configPath.toFile(), defaultConfig);
        System.out.printf(
                "[ConfigService] No se encontró '%s'. Se ha generado un archivo de ejemplo.%n",
                configPath);
    }

    private CommandConfig buildDefaultConfig() {
        List<CommandEntry> playCommands = List.of(
                new CommandEntry("Ver directorio actual", "dir"),
                new CommandEntry("Ver fecha del sistema", "echo Fecha actual: && date /t")
        );
        List<CommandEntry> stopCommands = List.of(
                new CommandEntry("Echo de cierre", "echo Detenido.")
        );
        TaskConfig exampleTask = new TaskConfig(
                "ejemplo_play",
                "Ejemplo — Ver Entorno",
                playCommands,
                stopCommands
        );
        return new CommandConfig(".", List.of(exampleTask));
    }
}
