package com.viaterminaldaemon;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * Entry point de ViaTerminal.
 *
 * Carga {@code main-view.fxml} y aplica el theme SpaceX ({@code main.css}).
 * Dimensiones y restricciones según spec-kit {@code 04-ui-ux.md}:
 * <ul>
 *   <li>Tamaño inicial: 900 × 680</li>
 *   <li>Mínimo: 680 × 520</li>
 * </ul>
 */
public class App extends Application {

    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("main-view.fxml")
        );
        Scene scene = new Scene(loader.load(), 900, 680);

        // El CSS ya está declarado en el FXML vía stylesheets="@css/main.css"
        // pero también lo registramos aquí como salvaguarda
        String css = getClass().getResource("css/main.css").toExternalForm();
        scene.getStylesheets().add(css);

        stage.setTitle("VIATERMINALDAEMON");
        stage.setMinWidth(680);
        stage.setMinHeight(520);
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
