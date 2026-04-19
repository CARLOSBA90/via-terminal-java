package com.viaterminaldaemon;

/**
 * Launcher for fat JAR.
 *
 * This class is required to launch JavaFX 11+ applications from a fat JAR.
 * If you run the App class directly from a fat JAR, JavaFX will fail to initialize
 * because the JavaFX runtime is loaded from the classpath rather than the module path,
 * and it requires the main class to NOT extend javafx.application.Application.
 */
public class Launcher {
    public static void main(String[] args) {
        App.main(args);
    }
}
