package com.demo.VulnTrack;

import com.demo.VulnTrack.service.ISoftwareService;

import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;

public final class SoftwareFormController {
    @FXML
    private DialogPane panel;
    @FXML
    private GridPane formulario;
    @FXML
    private Label activo;
    @FXML
    private ComboBox<CategoriaSoftware> categoria;
    @FXML
    private ComboBox<String> estado;
    @FXML
    private TextField nombre, version;
    @FXML
    private Label error;
    @FXML
    private ButtonType guardar, cancelar;
    private boolean guardando;

    @FXML
    private void initialize() {
        Ui.colorearDialogo(panel);
        categoria.getItems().setAll(CategoriaSoftware.values());
        estado.getItems().setAll("ACTIVO", "ACTIVO (DEPRECADO)", "EN MANTENIMIENTO", "INOPERATIVO", "DESCONOCIDO");
    }

    public void configurar(Dialog<Software> dialogo, ISoftwareService service, long activoId, Software original) {
        if (original != null && original.activoId() != activoId)
            throw new IllegalArgumentException("El software no pertenece a este activo.");
        activo.setText("Activo ID: " + activoId + (original == null ? " · SW-ID automático" : " · SW-ID: " + original.swId()));
        panel.setHeaderText(original == null ? "Agregar software o firmware" : "Editar instalación");
        if (original != null) {
            categoria.setValue(original.categoria());
            nombre.setText(original.nombre());
            version.setText(original.version());
            String estadoOriginal = original.estado();
            estado.setValue(estado.getItems().stream().filter(opcion -> opcion.equalsIgnoreCase(estadoOriginal)).findFirst().orElse(estadoOriginal));
        }
        dialogo.setOnCloseRequest(e -> {
            if (guardando) e.consume();
        });
        panel.lookupButton(guardar).addEventFilter(ActionEvent.ACTION, e -> {
            e.consume();
            if (guardando) return;
            CategoriaSoftware cat = categoria.getValue();
            String nom = nombre.getText(), ver = version.getText(), est = estado.getValue();
            Task<Software> tarea = new Task<>() {
                @Override
                protected Software call() {
                    return original == null ? service.registrar(activoId, cat, nom, ver, est) : service.editar(activoId, original.swId(), cat, nom, ver, est);
                }
            };
            ocupar(true);
            error.setText("Guardando…");
            tarea.setOnSucceeded(fin -> {
                ocupar(false);
                dialogo.setResult(tarea.getValue());
                dialogo.close();
            });
            tarea.setOnFailed(fin -> {
                ocupar(false);
                error.setText(tarea.getException().getMessage());
            });
            Thread hilo = new Thread(tarea, "guardar-software-sql");
            hilo.setDaemon(true);
            hilo.start();
        });
    }

    private void ocupar(boolean valor) {
        guardando = valor;
        formulario.setDisable(valor);
        panel.lookupButton(guardar).setDisable(valor);
        panel.lookupButton(cancelar).setDisable(valor);
    }
}
