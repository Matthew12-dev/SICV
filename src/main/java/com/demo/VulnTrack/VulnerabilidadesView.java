package com.demo.VulnTrack;
import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.repository.IVulnerabilidadRepository;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Window;
import java.io.IOException;
import java.util.Objects;

public final class VulnerabilidadesView {
    private VulnerabilidadesView() { }
    public static void mostrar(Window propietario, Software software) {
        try {
            mostrar(propietario.getScene(), software, AppContext.getInstance().getVulnerabilidadRepository());
        } catch (IOException ex) {
            Alert alerta = new Alert(Alert.AlertType.ERROR, "No se pudo abrir la vista de vulnerabilidades.");
            alerta.initOwner(propietario); alerta.showAndWait();
        }
    }
    static void mostrar(Scene scene, Software software, IVulnerabilidadRepository repository) throws IOException {
        FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(VulnerabilidadesView.class.getResource("vulnerabilidades-view.fxml")));
 loader.setControllerFactory(AppContext.getInstance()::getController);
        Parent raiz = loader.load();
        NavegacionVistas navegacion = NavegacionVistas.obtener(scene);
        VulnerabilidadesController controller = loader.getController();
        controller.configurarNavegacion(navegacion);
        controller.configurar(software, repository);
        navegacion.abrir(raiz, "VulnTrack · Vulnerabilidades · " + software.nombre());
    }
}
