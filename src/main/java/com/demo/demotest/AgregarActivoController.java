package com.demo.demotest;

import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import java.util.Objects;

public final class AgregarActivoController {
    @FXML private DialogPane panel;
    @FXML private GridPane formulario;
    @FXML private TextField hostname;
    @FXML private TextField ip;
    @FXML private ComboBox<TipoActivo> tipo;
    @FXML private TextField responsable;
    @FXML private Label error;
    @FXML private ButtonType guardar;
    @FXML private ButtonType cancelar;
    private boolean guardando;

    @FXML private void initialize() {
        tipo.getItems().setAll(TipoActivo.values());
    }

    public void configurar(Dialog<Activo> dialogo, InventarioService service) {
        Objects.requireNonNull(service);
        Button botonGuardar = (Button) panel.lookupButton(guardar);
        dialogo.setOnCloseRequest(evento -> { if (guardando) evento.consume(); });
        botonGuardar.addEventFilter(ActionEvent.ACTION, evento -> {
            evento.consume();
            if (guardando) return;
            String nombre = hostname.getText();
            String direccion = ip.getText();
            TipoActivo categoria = tipo.getValue();
            String encargado = responsable.getText();
            Task<Activo> tarea = new Task<>() {
                @Override protected Activo call() {
                    return service.registrar(nombre, direccion, categoria, encargado);
                }
            };
            ocupar(true);
            error.setText("Guardando en SQL Server…");
            tarea.setOnSucceeded(fin -> {
                ocupar(false);
                dialogo.setResult(tarea.getValue());
                dialogo.close();
            });
            tarea.setOnFailed(fin -> {
                ocupar(false);
                error.setText(tarea.getException().getMessage());
            });
            Thread hilo = new Thread(tarea, "guardar-activo-sql");
            hilo.setDaemon(true);
            hilo.start();
        });
    }

    private void ocupar(boolean valor) {
        guardando = valor;
        panel.lookupButton(guardar).setDisable(valor);
        panel.lookupButton(cancelar).setDisable(valor);
        formulario.setDisable(valor);
    }
}
