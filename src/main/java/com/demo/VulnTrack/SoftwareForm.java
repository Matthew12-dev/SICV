package com.demo.VulnTrack;

import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.service.ISoftwareService;

import javafx.fxml.FXMLLoader;
import javafx.scene.control.Dialog;
import javafx.stage.Window;

import java.io.IOException;
import java.util.Objects;

public final class SoftwareForm extends Dialog<Software> {
    public SoftwareForm(Window propietario, ISoftwareService service, long activoId, Software original) {
        initOwner(propietario);
        setTitle(original == null ? "Agregar software" : "Editar software");
        setResizable(true);
        FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(getClass().getResource("software-form-view.fxml")));
        loader.setControllerFactory(AppContext.getInstance()::getController);
        try {
            setDialogPane(loader.load());
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo cargar el formulario de software.", ex);
        }
        if (propietario.getScene().getRoot().getStyleClass().contains("modo-oscuro"))
            getDialogPane().getStyleClass().add("modo-oscuro");
        ((SoftwareFormController) loader.getController()).configurar(this, service, activoId, original);
    }
}
