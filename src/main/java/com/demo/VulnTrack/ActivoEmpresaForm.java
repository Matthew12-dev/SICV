package com.demo.VulnTrack;

import com.demo.VulnTrack.ActivoEmpresa.*;
import com.demo.VulnTrack.service.CatalogoService;
import javafx.event.ActionEvent;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class ActivoEmpresaForm {
    private ActivoEmpresaForm() {
    }

    static void mostrar(Window propietario, CatalogoService servicio, Categoria categoria, Ficha ficha, Consumer<Long> guardado) {
        Ui.tarea(() -> new Opciones(servicio.areas(), categoria == Categoria.PERSONA ? servicio.cuentasParaAsociar() : List.of()), opciones -> editar(propietario, servicio, categoria, ficha, opciones, guardado), ex -> Ui.error(propietario, ex));
    }

    private record Opciones(List<Area> areas, List<Cuenta> cuentas) {
    }

    private static void editar(Window propietario, CatalogoService servicio, Categoria categoria, Ficha ficha, Opciones opciones, Consumer<Long> guardado) {
        Dialog<Long> dialogo = new Dialog<>();
        dialogo.initOwner(propietario);
        dialogo.setTitle((ficha == null ? "Registrar · " : "Editar ficha · ") + categoria);
        dialogo.setResizable(true);
        DialogPane panel = dialogo.getDialogPane();
        panel.getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
        Button guardar = (Button) panel.lookupButton(ButtonType.OK);
        guardar.setText("Guardar");
        VistaFxml<GridPane> formulario = VistaFxml.cargar("activo-empresa-form.fxml");
        GridPane campos = formulario.raiz();
        ActivoEmpresa actual = ficha == null ? null : ficha.activo();
        TextField nombre = formulario.elemento("nombre");
        nombre.setText(actual == null ? "" : actual.nombre());
        ComboBox<Area> area = formulario.elemento("area");
        area.getItems().setAll(opciones.areas());
        if (actual == null) area.getSelectionModel().selectFirst();
        else
            opciones.areas().stream().filter(a -> a.id().equals(actual.areaId())).findFirst().ifPresent(area::setValue);
        area.setDisable(categoria == Categoria.HARDWARE);
        TextField responsable = formulario.elemento("responsable");
        responsable.setText(actual == null ? "" : actual.responsable());
        ComboBox<Estado> estado = opciones(formulario, "estado", Estado.values(), actual == null ? Estado.ACTIVO : actual.estado());
        ComboBox<Criticidad> criticidad = opciones(formulario, "criticidad", Criticidad.values(), actual == null ? Criticidad.SIN_CLASIFICAR : actual.criticidad());
        VBox camposEspecificos = formulario.elemento("camposEspecificos");
        Supplier<Datos> datos;
        if (categoria == Categoria.HARDWARE) {
            nombre.setEditable(false);
            responsable.setEditable(false);
            Ui.visibilidad(camposEspecificos, false);
            datos = () -> ficha == null ? null : ficha.datos();
        } else {
            datos = detalle(camposEspecificos, categoria, ficha == null ? null : ficha.datos(), opciones.cuentas());
        }
        Label error = formulario.elemento("error");
        panel.setContent(campos);
        Ui.tema(panel, propietario);
        Ui.protegerEscritura(dialogo);

        guardar.addEventFilter(ActionEvent.ACTION, evento -> {
            evento.consume();
            Area seleccionada = area.getValue();
            if (seleccionada == null) {
                error.setText("Selecciona un área.");
                return;
            }
            Datos especificos;
            try {
                especificos = datos.get();
            } catch (IllegalArgumentException ex) {
                error.setText(ex.getMessage());
                return;
            }
            ActivoEmpresa nuevo = new ActivoEmpresa(actual == null ? 0 : actual.id(), categoria, nombre.getText(), seleccionada.id().isEmpty() ? "" : seleccionada.nombre(), seleccionada.id(), responsable.getText(), estado.getValue(), criticidad.getValue());
            campos.setDisable(true);
            guardar.setDisable(true);
            error.setText("");
            Ui.tarea(() -> servicio.guardar(nuevo, especificos), id -> {
                guardar.setDisable(false);
                dialogo.setResult(id);
                dialogo.close();
            }, ex -> {
                campos.setDisable(false);
                guardar.setDisable(false);
                error.setText(ex.getMessage());
            });
        });
        dialogo.showAndWait().ifPresent(guardado);
    }

    private static Supplier<Datos> detalle(VBox contenedor, Categoria categoria, Datos actual, List<Cuenta> cuentas) {
        String archivo = switch (categoria) {
            case SOFTWARE -> "activo-software-campos.fxml";
            case INFORMACION -> "activo-informacion-campos.fxml";
            case PERSONA -> "activo-persona-campos.fxml";
            case SERVICIO -> "activo-servicio-campos.fxml";
            case HARDWARE -> throw new IllegalArgumentException("Hardware usa el formulario de inventario.");
        };
        VistaFxml<GridPane> campos = VistaFxml.cargar(archivo);
        contenedor.getChildren().setAll(campos.raiz());
        return switch (categoria) {
            case HARDWARE -> throw new IllegalArgumentException("Hardware usa el formulario de inventario.");
            case SOFTWARE -> {
                Producto producto = (Producto) actual;
                ComboBox<CategoriaSoftware> tipo = opciones(campos, "tipo", CategoriaSoftware.values(), producto == null ? CategoriaSoftware.OTRO : producto.tipo());
                TextField fabricante = campos.elemento("fabricante");
                fabricante.setText(producto == null ? "" : producto.fabricante());
                Ui.visibilidad(campos.elemento("nota"), producto != null);
                yield () -> new Producto(tipo.getValue(), fabricante.getText());
            }
            case INFORMACION -> {
                Informacion info = (Informacion) actual;
                ComboBox<Confidencialidad> confidencialidad = opciones(campos, "confidencialidad", Confidencialidad.values(), info == null ? Confidencialidad.INTERNA : info.confidencialidad());
                TextField ubicacion = campos.elemento("ubicacion");
                ubicacion.setText(info == null ? "" : info.ubicacion());
                yield () -> new Informacion(confidencialidad.getValue(), ubicacion.getText());
            }
            case PERSONA -> {
                Persona persona = (Persona) actual;
                TextField funcion = campos.elemento("funcion");
                funcion.setText(persona == null ? "" : persona.funcion());
                TextField contacto = campos.elemento("contacto");
                contacto.setText(persona == null ? "" : persona.contacto());
                ComboBox<Cuenta> cuenta = campos.elemento("cuenta");
                Cuenta sinCuenta = new Cuenta(0, "", "Sin cuenta asociada", "", Rol.USUARIO, false, false, "");
                cuenta.getItems().add(sinCuenta);
                cuenta.getItems().addAll(cuentas);
                cuenta.setValue(sinCuenta);
                if (persona != null && persona.cuentaId() != null) {
                    Cuenta anterior = cuentas.stream().filter(c -> c.id() == persona.cuentaId()).findFirst().orElseGet(() -> new Cuenta(persona.cuentaId(), "", "Cuenta #" + persona.cuentaId(), "", Rol.USUARIO, false, false, ""));
                    if (!cuentas.contains(anterior)) cuenta.getItems().add(anterior);
                    cuenta.setValue(anterior);
                }
                yield () -> new Persona(funcion.getText(), contacto.getText(), cuenta.getValue().id() == 0 ? null : cuenta.getValue().id());
            }
            case SERVICIO -> {
                Servicio servicio = (Servicio) actual;
                ComboBox<Modalidad> modalidad = opciones(campos, "modalidad", Modalidad.values(), servicio == null ? Modalidad.INTERNO : servicio.modalidad());
                TextField proveedor = campos.elemento("proveedor");
                proveedor.setText(servicio == null ? "" : servicio.proveedor());
                TextField referencia = campos.elemento("referencia");
                referencia.setText(servicio == null ? "" : servicio.referencia());
                yield () -> new Servicio(modalidad.getValue(), proveedor.getText(), referencia.getText());
            }
        };
    }

    private static <T> ComboBox<T> opciones(VistaFxml<?> vista, String id, T[] valores, T actual) {
        ComboBox<T> combo = vista.elemento(id);
        combo.getItems().setAll(valores);
        combo.setValue(actual);
        return combo;
    }
}
