package com.demo.VulnTrack;

import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.service.ICuentaService;

import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;


public final class CuentasView {
    private record Fila(Cuenta cuenta, boolean activa) {
    }

    private CuentasView() {
    }

    public static void mostrar(Scene scene) {
        mostrar(scene, AppContext.getInstance().getCuentaService());
    }

    static void mostrar(Scene scene, ICuentaService service) {
        if (!Sesion.exigir().administraCuentas())
            throw new SecurityException("No tienes permiso de gestión de cuentas.");
        VistaFxml<BorderPane> vista = VistaFxml.cargar("cuentas-view.fxml");
        TableView<Fila> tabla = vista.elemento("tabla");
        vista.columna("colUsuario", (Fila f) -> f.cuenta().usuario());
        vista.columna("colNombre", (Fila f) -> f.cuenta().nombre());
        vista.columna("colRol", (Fila f) -> f.cuenta().rol().name());
        vista.columna("colActiva", Fila::activa);
        vista.columna("colGestion", (Fila f) -> f.cuenta().administraCuentas());
        Label aviso = vista.elemento("aviso");
        ColumnasUniformes.configurar(tabla);
        Runnable cargar = () -> Ui.tarea(() -> service.listar().stream().map(c -> new Fila(c, service.activa(c.id()))).toList(), l -> {
            tabla.getItems().setAll(l);
            aviso.setText(l.size() + " cuentas");
        }, ex -> aviso.setText(ex.getMessage()));
        Button nuevo = vista.elemento("nuevo");
        Button editar = vista.elemento("editar");
        Button actualizar = vista.elemento("actualizar");
        nuevo.setOnAction(e -> formulario(scene, service, null, cargar));
        editar.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());
        editar.setOnAction(e -> formulario(scene, service, tabla.getSelectionModel().getSelectedItem(), cargar));
        actualizar.setOnAction(e -> cargar.run());
        Ui.alHacerDobleClic(tabla, editar::fire);
        vista.abrir(scene, "VulnTrack · Cuentas", null);
        cargar.run();
    }

    private static void formulario(Scene scene, ICuentaService service, Fila fila, Runnable fin) {
        Dialog<Void> d = new Dialog<>();
        d.initOwner(scene.getWindow());
        d.setTitle(fila == null ? "Crear cuenta" : "Editar cuenta / restablecer acceso");
        VistaFxml<GridPane> formulario = VistaFxml.cargar("cuenta-form.fxml");
        GridPane g = formulario.raiz();
        TextField usuario = formulario.elemento("usuario");
        TextField nombre = formulario.elemento("nombre");
        TextField correo = formulario.elemento("correo");
        TextField especialidad = formulario.elemento("especialidad");
        ComboBox<Rol> rol = formulario.elemento("rol");
        rol.getItems().setAll(Rol.values());
        CheckBox activa = formulario.elemento("activa");
        CheckBox gestion = formulario.elemento("gestion");
        PasswordField nueva = formulario.elemento("nueva");
        PasswordField admin = formulario.elemento("admin");
        Label error = formulario.elemento("error");
        if (fila != null) {
            nueva.setPromptText("Vacío: conservar; nueva: exigir cambio al iniciar");
            Cuenta c = fila.cuenta();
            usuario.setText(c.usuario());
            nombre.setText(c.nombre());
            correo.setText(c.correo());
            especialidad.setText(c.especialidad());
            rol.setValue(c.rol());
            activa.setSelected(fila.activa());
            gestion.setSelected(c.administraCuentas());
        } else rol.setValue(Rol.USUARIO);
        d.getDialogPane().setContent(g);
        d.getDialogPane().getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
        Ui.tema(d.getDialogPane(), scene.getWindow());
        Ui.protegerEscritura(d);
        d.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            e.consume();
            String u = usuario.getText(), n = nombre.getText(), c = correo.getText(), es = especialidad.getText(), ar = null;
            Rol r = rol.getValue();
            boolean ac = activa.isSelected(), ge = gestion.isSelected();
            char[] np = nueva.getText().toCharArray(), ap = admin.getText().toCharArray();
            admin.clear();
            nueva.clear();
            g.setDisable(true);
            d.getDialogPane().lookupButton(ButtonType.OK).setDisable(true);
            Ui.tarea(() -> {
                service.guardar(fila == null ? 0 : fila.cuenta().id(), u, n, c, r, ac, ge, es, ar, np, ap);
                return true;
            }, res -> {
                Ui.finalizarEscritura(d);
                fin.run();
            }, ex -> {
                g.setDisable(false);
                d.getDialogPane().lookupButton(ButtonType.OK).setDisable(false);
                error.setText(ex.getMessage());
            });
        });
        d.showAndWait();
    }

}
