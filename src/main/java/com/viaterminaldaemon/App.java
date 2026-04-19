package com.viaterminaldaemon;

import javafx.application.Application;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

public class App extends Application {

    @Override
    public void start(Stage stage) {
        // En base a la especificación SpaceX, usamos un fondo negro abosluto
        Scene scene = new Scene(new Group(), 900, 680, Color.web("#000000"));
        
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
