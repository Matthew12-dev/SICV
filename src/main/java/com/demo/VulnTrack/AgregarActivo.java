package com.demo.VulnTrack;
import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.service.IInventarioService;


import javafx.fxml.FXMLLoader;
import javafx.scene.control.Dialog;
import javafx.stage.Window;
import java.io.IOException;
import java.util.Objects;

/** Diálogo cuyo diseño se mantiene en agregar-activo-view.fxml. */
public final class AgregarActivo extends Dialog<Activo> {
    public AgregarActivo(Window propietario, IInventarioService service) {
        this(propietario, service, null);
    }

    public AgregarActivo(Window propietario, IInventarioService service, Activo activo) {
        initOwner(propietario);
        setTitle(activo == null ? "Agregar activo" : "Editar activo");
        setResizable(true);
        FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(
                AgregarActivo.class.getResource("agregar-activo-view.fxml")));
 loader.setControllerFactory(AppContext.getInstance()::getController);
        try {
            setDialogPane(loader.load());
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo cargar el formulario de registro.", ex);
        }
        if (propietario.getScene().getRoot().getStyleClass().contains("modo-oscuro")) {
            getDialogPane().getStyleClass().add("modo-oscuro");
        }
        AgregarActivoController controller = loader.getController();
        controller.configurar(this, service, activo);
    }
}
