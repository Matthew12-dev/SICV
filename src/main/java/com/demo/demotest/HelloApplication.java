package com.demo.demotest;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class HelloApplication extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        InventarioService service = new InventarioService(new ActivoRepositorySqlServer());
        FXMLLoader loader = new FXMLLoader(java.util.Objects.requireNonNull(
                HelloApplication.class.getResource("inventario-view.fxml")));
        Parent root = loader.load();
        InventarioController controller = loader.getController();
        controller.configurar(service);
        Scene scene = new Scene(root, 1050, 620);
        stage.setTitle("VulnTrack — Inventario de activos");
        stage.setMinWidth(760);
        stage.setMinHeight(460);
        stage.setScene(scene);
        stage.setMaximized(true);
        stage.show();
    }
}
