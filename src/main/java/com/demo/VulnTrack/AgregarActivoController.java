package com.demo.VulnTrack;

import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.service.IInventarioService;


import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;

import java.util.Objects;

public final class AgregarActivoController {
    @FXML
    private DialogPane panel;
    @FXML
    private GridPane formulario;
    @FXML
    private TextField hostname;
    @FXML
    private TextField ip;
    @FXML
    private ComboBox<TipoActivo> tipo;
    @FXML
    private TextField responsable;
    @FXML
    private Label error;
    @FXML
    private ButtonType guardar;
    @FXML
    private ButtonType cancelar;
    @FXML
    private TextField mac;
    @FXML
    private TextField serial;
    @FXML
    private TextField area;
    @FXML
    private TextField areaId;
    private boolean guardando;

    @FXML
    private void buscarArea() {
        var propietario = panel.getScene().getWindow();
        Ui.tarea(AppContext.getInstance().getCatalogoService()::areas, areas -> {
            Area seleccionada = areas.stream().filter(a -> a.id().equals(areaId.getText())).findFirst().orElse(null);
            ChoiceDialog<Area> dialogo = new ChoiceDialog<>(seleccionada, areas);
            dialogo.initOwner(propietario);
            dialogo.setTitle("Área del equipo");
            dialogo.setHeaderText("Selecciona el área del inventario");
            Ui.tema(dialogo.getDialogPane(), propietario);
            dialogo.showAndWait().ifPresent(a -> {
                area.setText(a.id().isEmpty() ? "" : a.nombre());
                areaId.setText(a.id());
            });
        }, ex -> Ui.error(propietario, ex));
    }

    @FXML
    private void initialize() {
        Ui.colorearDialogo(panel);
        tipo.getItems().setAll(TipoActivo.values());
    }

    public void configurar(Dialog<Activo> dialogo, IInventarioService service) {
        configurar(dialogo, service, null);
    }

    public void configurar(Dialog<Activo> dialogo, IInventarioService service, Activo activo) {
        Objects.requireNonNull(service);
        if (activo != null) {
            panel.setHeaderText("Edita los datos del activo");
            hostname.setText(activo.hostname());
            ip.setText(Objects.toString(activo.direccionIp(), ""));
            tipo.setValue(activo.tipo());
            responsable.setText(activo.responsable());
            mac.setText(Objects.toString(activo.direccionMac(), ""));
            serial.setText(activo.serial());
            area.setText(activo.area());
            areaId.setText(activo.areaId());
        }
        Button botonGuardar = (Button) panel.lookupButton(guardar);
        dialogo.setOnCloseRequest(evento -> {
            if (guardando) evento.consume();
        });
        botonGuardar.addEventFilter(ActionEvent.ACTION, evento -> {
            evento.consume();
            if (guardando) return;
            String nombre = hostname.getText();
            String direccion = ip.getText();
            TipoActivo categoria = tipo.getValue();
            String encargado = responsable.getText();
            String direccionMac = mac.getText(), numeroSerial = serial.getText();
            String nombreArea = area.getText(), codigoArea = areaId.getText();
            Task<Activo> tarea = new Task<>() {
                @Override
                protected Activo call() {
                    return activo == null ? service.registrar(nombre, direccion, categoria, encargado, direccionMac, numeroSerial, nombreArea, codigoArea) : service.editar(activo.id(), nombre, direccion, categoria, encargado, direccionMac, numeroSerial, nombreArea, codigoArea);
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
