package com.demo.VulnTrack;
import com.demo.VulnTrack.config.AppContext;


import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class HelloApplication extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        AppContext.getInstance();
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.setMaximized(true);
        LoginView.mostrar(stage);
    }
    @Override
    public void stop() { AppContext.getInstance().destroy(); }
}
