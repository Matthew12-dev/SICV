package com.demo.VulnTrack;

import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.service.CatalogoService;
import javafx.event.ActionEvent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;

final class AreasView {
    private AreasView() {
    }

    static void mostrar(Scene escena) {
        CatalogoService servicio = AppContext.getInstance().getCatalogoService();
        VistaFxml<BorderPane> vista = VistaFxml.cargar("areas-view.fxml");
        TableView<Area> tabla = vista.elemento("tabla");
        vista.columna("colId", Area::id);
        vista.columna("colNombre", Area::nombre);
        vista.columna("colCuenta", (Area a) -> a.cuenta() == null ? "Sin cuenta" : a.cuenta());
        ColumnasUniformes.configurar(tabla);
        Button actualizar = vista.elemento("actualizar");
        Label aviso = vista.elemento("aviso");
        Runnable recargar = () -> {
            actualizar.setDisable(true);
            Ui.tarea(servicio::areas, areas -> {
                tabla.getItems().setAll(areas);
                aviso.setText("");
                actualizar.setDisable(false);
            }, ex -> {
                aviso.setText(ex.getMessage());
                actualizar.setDisable(false);
            });
        };
        actualizar.setOnAction(e -> recargar.run());
        Button nueva = vista.elemento("nueva");
        Button editar = vista.elemento("editar");
        boolean puedeEditar = Seguridad.es(Rol.TECNICO);
        Ui.visibilidad(nueva, puedeEditar);
        Ui.visibilidad(editar, puedeEditar);
        if (puedeEditar) {
            editar.setDisable(true);
            tabla.getSelectionModel().selectedItemProperty().addListener((obs, anterior, seleccion) -> editar.setDisable(seleccion == null || seleccion.id().isEmpty()));
            nueva.setOnAction(e -> editar(escena.getWindow(), servicio, null, recargar));
            editar.setOnAction(e -> editar(escena.getWindow(), servicio, tabla.getSelectionModel().getSelectedItem(), recargar));
            Ui.alHacerDobleClic(tabla, editar::fire);
        }
        vista.abrir(escena, "VulnTrack · Áreas", recargar);
    }

    private static void editar(Window propietario, CatalogoService servicio, Area actual, Runnable recargar) {
        Ui.tarea(servicio::cuentasParaAsociar, cuentas -> {
            Dialog<Void> dialogo = new Dialog<>();
            dialogo.initOwner(propietario);
            dialogo.setTitle(actual == null ? "Nueva área" : "Editar área");
            VistaFxml<GridPane> formulario = VistaFxml.cargar("area-form.fxml");
            GridPane campos = formulario.raiz();
            TextField id = formulario.elemento("id");
            id.setText(actual == null ? "" : actual.id());
            id.setEditable(actual == null);
            TextField nombre = formulario.elemento("nombre");
            nombre.setText(actual == null ? "" : actual.nombre());
            ComboBox<Cuenta> cuenta = formulario.elemento("cuenta");
            cuenta.getItems().setAll(cuentas);
            if (actual != null)
                cuentas.stream().filter(c -> Long.valueOf(c.id()).equals(actual.cuentaId())).findFirst().ifPresent(cuenta::setValue);
            Label error = formulario.elemento("error");
            dialogo.getDialogPane().setContent(campos);
            dialogo.getDialogPane().getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
            Ui.tema(dialogo.getDialogPane(), propietario);
            Ui.protegerEscritura(dialogo);
            Button guardar = (Button) dialogo.getDialogPane().lookupButton(ButtonType.OK);
            guardar.setText("Guardar");
            guardar.addEventFilter(ActionEvent.ACTION, e -> {
                e.consume();
                String codigo = id.getText(), descripcion = nombre.getText();
                Cuenta asociada = cuenta.getValue();
                campos.setDisable(true);
                guardar.setDisable(true);
                Ui.tarea(() -> {
                    servicio.guardarArea(codigo, descripcion, asociada == null ? null : asociada.id(), actual == null);
                    return true;
                }, fin -> {
                    Ui.finalizarEscritura(dialogo);
                    recargar.run();
                }, ex -> {
                    campos.setDisable(false);
                    guardar.setDisable(false);
                    error.setText(ex.getMessage());
                });
            });
            dialogo.showAndWait();
        }, ex -> Ui.error(propietario, ex));
    }
}
