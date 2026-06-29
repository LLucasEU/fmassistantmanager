package com.fm.assman;

import com.fm.assman.controller.AppController;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Point d'entrée de l'application FM Scouting Tool.
 * Toute la logique est déléguée à {@link AppController}.
 */
public class AssmantoolApplication extends Application {

    @Override
    public void start(Stage stage) {
        new AppController().start(stage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
