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
 * Servicio local responsable de leer y parsear {@code commands.json}.
 *
 * <p>Ciclo de vida de {@link #load()}:
 * <ol>
 *   <li>Busca {@code commands.json} en el directorio de ejecución actual.</li>
 *   <li>Si no existe, lo autogenera con un ejemplo funcional y lanza una señal informativa.</li>
 *   <li>Si existe pero está malformado, lanza {@link InvalidConfigException}.</li>
 *   <li>En caso de éxito, retorna el {@link CommandConfig} parseado.</li>
 * </ol>
 */
public class ConfigService {

    private static final String CONFIG_FILE_NAME = "commands.json";

    private final Path configPath;
    private final ObjectMapper mapper;

    /** Constructor por defecto: busca {@code commands.json} en el directorio de trabajo actual. */
    public ConfigService() {
        this(Path.of(System.getProperty("user.dir"), CONFIG_FILE_NAME));
    }

    /**
     * Constructor inyectable (usado en tests para apuntar a rutas temporales).
     *
     * @param configPath Ruta absoluta al archivo de configuración.
     */
    public ConfigService(Path configPath) {
        this.configPath = configPath;
        this.mapper = new ObjectMapper();
    }

    /**
     * Carga la configuración desde disco.
     *
     * @return {@link CommandConfig} parseado y listo para usar.
     * @throws InvalidConfigException si el archivo existe pero el JSON está malformado.
     * @throws IOException            si ocurre un error inesperado de I/O al leer/escribir el archivo.
     */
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

    // -------------------------------------------------------------------------
    // Helpers privados
    // -------------------------------------------------------------------------

    /**
     * Genera un {@code commands.json} de ejemplo con estructura válida en el path configurado.
     * Sirve como plantilla para que el usuario sepa cómo estructurar sus propios comandos.
     */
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
