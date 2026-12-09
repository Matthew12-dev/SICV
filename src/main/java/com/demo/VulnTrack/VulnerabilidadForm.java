package com.demo.VulnTrack;

import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.service.IVulnerabilidadService;

import javafx.fxml.FXMLLoader;
import javafx.scene.control.Dialog;
import javafx.stage.Window;

import java.io.IOException;
import java.util.Objects;

public final class VulnerabilidadForm extends Dialog<Vulnerabilidad> {
    public VulnerabilidadForm(Window propietario, IVulnerabilidadService service, long swId, Vulnerabilidad original) {
        initOwner(propietario);
        setTitle(original == null ? "Agregar vulnerabilidad" : "Editar vulnerabilidad");
        setResizable(true);
        FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(getClass().getResource("vulnerabilidad-form-view.fxml")));
        loader.setControllerFactory(AppContext.getInstance()::getController);
        try {
            setDialogPane(loader.load());
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo cargar el formulario de vulnerabilidad.", ex);
        }
        if (propietario.getScene().getRoot().getStyleClass().contains("modo-oscuro"))
            getDialogPane().getStyleClass().add("modo-oscuro");
        ((VulnerabilidadFormController) loader.getController()).configurar(this, service, swId, original);
    }
}
