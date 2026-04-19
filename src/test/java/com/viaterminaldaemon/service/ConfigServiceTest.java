package com.viaterminaldaemon.service;

import com.viaterminaldaemon.exception.InvalidConfigException;
import com.viaterminaldaemon.model.CommandConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * T-014: Pruebas unitarias de {@link ConfigService}.
 *
 * <p>Escenarios cubiertos:
 * <ul>
 *   <li>JSON válido   → retorna {@link CommandConfig} con datos correctos.</li>
 *   <li>JSON dañado   → lanza {@link InvalidConfigException}.</li>
 *   <li>Archivo ausente → autogenera el archivo y retorna un {@link CommandConfig} válido.</li>
 * </ul>
 */
class ConfigServiceTest {

    @TempDir
    Path tempDir;

    // ------------------------------------------------------------------
    // Escenario 1: JSON válido
    // ------------------------------------------------------------------

    @Test
    void load_withValidJson_returnsCommandConfig() throws IOException {
        // Arrange
        String json = """
                {
                  "workingDirectory": "/projects/my-app",
                  "tasks": [
                    {
                      "id": "build",
                      "name": "Build App",
                      "play": [{"label": "Compilar", "command": "mvn clean install"}],
                      "stop": [{"label": "Parar", "command": "echo stop"}]
                    }
                  ]
                }
                """;
        Path configFile = tempDir.resolve("commands.json");
        Files.writeString(configFile, json);

        ConfigService service = new ConfigService(configFile);

        // Act
        CommandConfig config = service.load();

        // Assert
        assertNotNull(config, "CommandConfig no debe ser null con un JSON válido");
        assertEquals("/projects/my-app", config.workingDirectory());
        assertEquals(1, config.tasks().size());
        assertEquals("build", config.tasks().get(0).id());
        assertEquals("Compilar", config.tasks().get(0).play().get(0).label());
    }

    // ------------------------------------------------------------------
    // Escenario 2: JSON malformado
    // ------------------------------------------------------------------

    @Test
    void load_withMalformedJson_throwsInvalidConfigException() throws IOException {
        // Arrange
        Path configFile = tempDir.resolve("commands.json");
        Files.writeString(configFile, "{ esto no es json válido %%%");

        ConfigService service = new ConfigService(configFile);

        // Act & Assert
        assertThrows(
                InvalidConfigException.class,
                service::load,
                "Debe lanzar InvalidConfigException con JSON malformado"
        );
    }

    // ------------------------------------------------------------------
    // Escenario 3: Archivo no encontrado → autogeneración
    // ------------------------------------------------------------------

    @Test
    void load_whenFileMissing_autogeneratesAndReturnsDefaultConfig() throws IOException {
        // Arrange: apuntamos a un archivo que NO existe aún
        Path configFile = tempDir.resolve("commands.json");
        assertFalse(Files.exists(configFile), "El archivo no debe existir antes del test");

        ConfigService service = new ConfigService(configFile);

        // Act
        CommandConfig config = service.load();

        // Assert: retorna config válida
        assertNotNull(config, "Debe retornar un CommandConfig con valores por defecto");
        assertNotNull(config.workingDirectory(), "workingDirectory no debe ser null");
        assertFalse(config.tasks().isEmpty(), "Debe haber al menos una tarea de ejemplo");

        // Assert: el archivo fue creado en disco
        assertTrue(Files.exists(configFile), "El archivo commands.json debe haberse autogenerado");
    }
}
