package com.demo.VulnTrack;

import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.repository.ISoftwareRepository;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Window;

import java.io.IOException;
import java.util.Objects;

public final class SoftwaresView {
    private SoftwaresView() {
    }

    public static void mostrar(Window propietario, Activo activo) {
        try {
            mostrar(propietario.getScene(), activo, AppContext.getInstance().getSoftwareRepository());
        } catch (IOException ex) {
            Alert alerta = new Alert(Alert.AlertType.ERROR, "No se pudo abrir la vista de instalaciones.");
            alerta.initOwner(propietario);
            alerta.showAndWait();
        }
    }

    static void mostrar(Scene scene, Activo activo, ISoftwareRepository repository) throws IOException {
        FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(SoftwaresView.class.getResource("softwares-view.fxml")));
        loader.setControllerFactory(AppContext.getInstance()::getController);
        Parent raiz = loader.load();
        NavegacionVistas navegacion = NavegacionVistas.obtener(scene);
        SoftwaresController controller = loader.getController();
        controller.configurarNavegacion(navegacion);
        controller.configurar(activo, repository);
        navegacion.abrir(raiz, "VulnTrack · Software · " + activo.hostname());
    }
}
