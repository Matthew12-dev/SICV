package com.demo.VulnTrack;

import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.repository.AuditoriaRepository;
import javafx.event.ActionEvent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.LinkedHashSet;
import java.util.Set;

final class AuditoriaView {
    private AuditoriaView() {
    }

    static void mostrar(Scene escena) {
        AuditoriaRepository repositorio = AppContext.getInstance().getAuditoriaRepository();
        VistaFxml<BorderPane> vista = VistaFxml.cargar("auditoria-view.fxml");
        TableView<Auditoria> tabla = vista.elemento("tabla");
        vista.columna("colFecha", (Auditoria a) -> a.fecha().toString().replace('T', ' '));
        vista.columna("colAccion", Auditoria::accion);
        vista.columna("colEntidad", Auditoria::entidad);
        vista.columna("colAutor", Auditoria::actor);
        vista.columna("colEspecialistas", Auditoria::especialistas);
        ColumnasUniformes.configurar(tabla);
        Button actualizar = vista.elemento("actualizar");
        Button detalle = vista.elemento("detalle");
        detalle.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());
        detalle.setOnAction(e -> detalle(escena.getWindow(), tabla.getSelectionModel().getSelectedItem()));
        Ui.alHacerDobleClic(tabla, detalle::fire);
        Label aviso = vista.elemento("aviso");
        Runnable recargar = () -> {
            actualizar.setDisable(true);
            Ui.tarea(repositorio::listar, eventos -> {
                tabla.getItems().setAll(eventos);
                aviso.setText("Eventos recientes · " + eventos.size());
                actualizar.setDisable(false);
            }, ex -> {
                aviso.setText(ex.getMessage());
                actualizar.setDisable(false);
            });
        };
        actualizar.setOnAction(e -> recargar.run());
        Button nueva = vista.elemento("nueva");
        boolean puedeRegistrar = Seguridad.es(Rol.ESPECIALISTA);
        Ui.visibilidad(nueva, puedeRegistrar);
        if (puedeRegistrar) {
            nueva.setOnAction(e -> registrar(escena.getWindow(), repositorio, recargar));
        }
        vista.abrir(escena, "VulnTrack · Auditoría", recargar);
    }

    private static void detalle(Window propietario, Auditoria auditoria) {
        Dialog<Void> dialogo = new Dialog<>();
        dialogo.initOwner(propietario);
        dialogo.setTitle("Auditoría #" + auditoria.id());
        dialogo.setHeaderText(auditoria.accion());
        dialogo.getDialogPane().setContent(Ui.detalleTexto(auditoria.detalle()));
        dialogo.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        Ui.tema(dialogo.getDialogPane(), propietario);
        dialogo.showAndWait();
    }

    private static void registrar(Window propietario, AuditoriaRepository repositorio, Runnable recargar) {
        Ui.tarea(repositorio::especialistas, especialistas -> {
            long actor = Sesion.exigir().id();
            Dialog<Void> dialogo = new Dialog<>();
            dialogo.initOwner(propietario);
            dialogo.setTitle("Registrar auditoría");
            VistaFxml<GridPane> formulario = VistaFxml.cargar("auditoria-form.fxml");
            GridPane campos = formulario.raiz();
            TextField accion = formulario.elemento("accion");
            TextArea detalle = formulario.elemento("detalle");
            VBox opciones = formulario.elemento("opciones");
            Set<Long> seleccion = new LinkedHashSet<>();
            for (Cuenta cuenta : especialistas) {
                if (cuenta.id() == actor) continue;
                CheckBox opcion = new CheckBox(cuenta.nombre() + " · " + cuenta.usuario());
                opcion.selectedProperty().addListener((obs, anterior, marcado) -> {
                    if (marcado) seleccion.add(cuenta.id());
                    else seleccion.remove(cuenta.id());
                });
                opciones.getChildren().add(opcion);
            }
            boolean mostrarEquipo = !opciones.getChildren().isEmpty();
            Ui.visibilidad(formulario.elemento("etiquetaEquipo"), mostrarEquipo);
            Ui.visibilidad(formulario.elemento("equipo"), mostrarEquipo);
            Label error = formulario.elemento("error");
            dialogo.getDialogPane().setContent(campos);
            dialogo.getDialogPane().getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
            Ui.tema(dialogo.getDialogPane(), propietario);
            Ui.protegerEscritura(dialogo);
            Button guardar = (Button) dialogo.getDialogPane().lookupButton(ButtonType.OK);
            guardar.setText("Registrar");
            guardar.addEventFilter(ActionEvent.ACTION, e -> {
                e.consume();
                String titulo = accion.getText(), descripcion = detalle.getText();
                Set<Long> participantes = Set.copyOf(seleccion);
                campos.setDisable(true);
                guardar.setDisable(true);
                Ui.tarea(() -> repositorio.registrar(titulo, descripcion, participantes), id -> {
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
