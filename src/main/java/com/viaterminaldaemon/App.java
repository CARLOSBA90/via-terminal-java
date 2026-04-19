package com.viaterminaldaemon;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.io.IOException;

/**
 * Entry point de ViaTerminal.
 */
public class App extends Application {

    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(
                getClass().getResource("main-view.fxml"));
        Scene scene = new Scene(loader.load(), 900, 408);

        String css = getClass().getResource("css/main.css").toExternalForm();
        scene.getStylesheets().add(css);

        stage.setTitle("VIA-TERMINAL");
        stage.initStyle(StageStyle.UNDECORATED);
        stage.setMinWidth(680);
        stage.setMinHeight(312);
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
