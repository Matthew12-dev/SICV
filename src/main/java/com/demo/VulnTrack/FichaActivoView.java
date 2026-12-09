package com.demo.VulnTrack;

import com.demo.VulnTrack.ActivoEmpresa.*;
import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.service.CatalogoService;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class FichaActivoView {
    private final Scene escena;
    private final CatalogoService servicio;
    private final long id;
    private final boolean editable = Seguridad.es(Rol.TECNICO);
    private final VistaFxml<BorderPane> vista = VistaFxml.cargar("ficha-activo-view.fxml");
    private final TabPane pestanas = vista.elemento("pestanas");
    private final Label aviso = vista.elemento("aviso");
    private final Label nombre = vista.elemento("nombre");
    private final Tab fichaTab = vista.elemento("ficha");
    private final Tab relacionesTab = vista.elemento("relaciones");
    private final Tab instalacionesTab = vista.elemento("instalaciones");
    private final Tab incidenciasTab = vista.elemento("incidencias");
    private final TableView<Relacion> relaciones = vista.elemento("tablaRelaciones");
    private final TableView<Instalacion> instalaciones = vista.elemento("tablaInstalaciones");
    private final TableView<Incidencia> incidencias = vista.elemento("tablaIncidencias");
    private final BooleanProperty ocupado = new SimpleBooleanProperty();
    private Ficha fichaActual;

    private FichaActivoView(Scene escena, CatalogoService servicio, long id) {
        this.escena = escena;
        this.servicio = servicio;
        this.id = id;
        Button actualizar = vista.elemento("actualizar");
        actualizar.disableProperty().bind(ocupado);
        actualizar.setOnAction(e -> actualizar());
        pestanas.disableProperty().bind(ocupado);
        pestanas.getTabs().clear();
        configurarRelaciones();
        configurarInstalaciones();
        configurarIncidencias();
    }

    static void mostrar(Scene escena, CatalogoService servicio, long id) {
        FichaActivoView ficha = new FichaActivoView(escena, servicio, id);
        ficha.vista.abrir(escena, "VulnTrack · Ficha de activo", ficha::actualizar);
    }

    private void actualizar() {
        consultar(() -> servicio.ficha(id), this::renderizar);
    }

    private void renderizar(Ficha ficha) {
        int seleccion = Math.max(0, pestanas.getSelectionModel().getSelectedIndex());
        fichaActual = ficha;
        nombre.setText(ficha.activo().nombre() + " · " + ficha.activo().categoria());
        datos(ficha);
        cargarFilas(relaciones, ficha.relaciones());
        pestanas.getTabs().setAll(fichaTab, relacionesTab);
        switch (ficha.activo().categoria()) {
            case HARDWARE, SOFTWARE, SERVICIO -> {
                cargarFilas(instalaciones, ficha.instalaciones());
                cargarFilas(incidencias, ficha.incidencias());
                boolean servicioEditable = editable && ficha.activo().categoria() == Categoria.SERVICIO;
                Ui.visibilidad(vista.elemento("vincularInstalacion"), servicioEditable);
                Ui.visibilidad(vista.elemento("desvincularInstalacion"), servicioEditable);
                pestanas.getTabs().addAll(instalacionesTab, incidenciasTab);
            }
            case INFORMACION, PERSONA -> {
            }
        }
        pestanas.getSelectionModel().select(Math.min(seleccion, pestanas.getTabs().size() - 1));
    }

    private void datos(Ficha ficha) {
        ActivoEmpresa activo = ficha.activo();
        Button editarFicha = vista.elemento("editarFicha");
        Button verSoftware = vista.elemento("verSoftware");
        Button editarEquipo = vista.elemento("editarEquipo");
        boolean esHardware = ficha.datos() instanceof Hardware;
        Ui.visibilidad(editarFicha, editable);
        Ui.visibilidad(verSoftware, esHardware);
        Ui.visibilidad(editarEquipo, editable && esHardware);
        if (editable)
            editarFicha.setOnAction(e -> ActivoEmpresaForm.mostrar(escena.getWindow(), servicio, activo.categoria(), ficha, guardado -> actualizar()));
        VBox contenedor = vista.elemento("camposFicha");
        String categoria = activo.categoria().name().toLowerCase(Locale.ROOT);
        VistaFxml<GridPane> campos = VistaFxml.cargar("ficha-" + categoria + "-campos.fxml");
        contenedor.getChildren().setAll(campos.raiz());
        valor(vista.elemento("idFicha"), activo.id());
        valor(vista.elemento("areaFicha"), activo.area());
        valor(vista.elemento("responsableFicha"), activo.responsable());
        valor(vista.elemento("estadoFicha"), activo.estado());
        valor(vista.elemento("criticidadFicha"), activo.criticidad());
        switch (ficha.datos()) {
            case Hardware hardware -> {
                Activo equipo = hardware.equipo();
                valor(campos.elemento("idInventario"), equipo.id());
                valor(campos.elemento("tipo"), equipo.tipo());
                valor(campos.elemento("ipv4"), equipo.direccionIp());
                valor(campos.elemento("mac"), equipo.direccionMac());
                valor(campos.elemento("serial"), equipo.serial());
                valor(campos.elemento("idArea"), equipo.areaId());
                verSoftware.setOnAction(e -> SoftwaresView.mostrar(escena.getWindow(), equipo));
                if (editable)
                    editarEquipo.setOnAction(e -> EditarActivo.crear(escena.getWindow(), AppContext.getInstance().getInventarioService(), equipo).showAndWait().ifPresent(guardado -> actualizar()));
            }
            case Producto producto -> {
                valor(campos.elemento("tipo"), producto.tipo());
                valor(campos.elemento("fabricante"), producto.fabricante());
            }
            case Informacion info -> {
                valor(campos.elemento("confidencialidad"), info.confidencialidad());
                valor(campos.elemento("ubicacion"), info.ubicacion());
            }
            case Persona persona -> {
                valor(campos.elemento("funcion"), persona.funcion());
                valor(campos.elemento("contacto"), persona.contacto());
                Label cuenta = campos.elemento("idCuenta");
                Ui.visibilidad(campos.elemento("etiquetaCuenta"), editable);
                Ui.visibilidad(cuenta, editable);
                if (editable) valor(cuenta, persona.cuentaId());
            }
            case Servicio datos -> {
                valor(campos.elemento("modalidad"), datos.modalidad());
                valor(campos.elemento("proveedor"), datos.proveedor());
                valor(campos.elemento("referencia"), datos.referencia());
            }
        }
    }

    private void configurarRelaciones() {
        vista.columna("colRelacion", (Relacion r) -> r.etiqueta(id));
        vista.columna("colRelacionado", (Relacion r) -> r.relacionado().nombre());
        vista.columna("colCategoria", (Relacion r) -> r.relacionado().categoria());
        vista.columna("colArea", (Relacion r) -> r.relacionado().area());
        ColumnasUniformes.configurar(relaciones);
        Button abrir = vista.elemento("abrirRelacion");
        seleccion(relaciones, abrir, r -> mostrar(escena, servicio, r.relacionado().id()));
        Ui.alHacerDobleClic(relaciones, abrir::fire);
        Button vincular = vista.elemento("vincularActivo");
        Button desvincular = vista.elemento("desvincularActivo");
        Ui.visibilidad(vincular, editable);
        Ui.visibilidad(desvincular, editable);
        if (editable) {
            vincular.setOnAction(e -> consultar(() -> servicio.listar(null), filas -> vincular(fichaActual, filas)));
            seleccion(relaciones, desvincular, relacion -> {
                if (confirmar("¿Desvincular «" + relacion.relacionado().nombre() + "» de la ficha?"))
                    guardar(() -> servicio.desvincular(relacion));
            });
        }
    }

    private void configurarInstalaciones() {
        vista.columna("colSwId", (Instalacion i) -> i.software().swId());
        vista.columna("colSoftware", (Instalacion i) -> i.software().nombre());
        vista.columna("colVersion", (Instalacion i) -> i.software().version());
        vista.columna("colEquipo", Instalacion::equipo);
        vista.columna("colEstado", (Instalacion i) -> i.software().estado());
        ColumnasUniformes.configurar(instalaciones);
        Button vulnerabilidades = vista.elemento("verVulnerabilidades");
        seleccion(instalaciones, vulnerabilidades, i -> VulnerabilidadesView.mostrar(escena.getWindow(), i.software()));
        Ui.alHacerDobleClic(instalaciones, vulnerabilidades::fire);
        seleccion(instalaciones, vista.elemento("verEquipo"), i -> mostrar(escena, servicio, i.equipoId()));
        Button verProducto = vista.elemento("verProducto");
        seleccion(instalaciones, verProducto, i -> mostrar(escena, servicio, i.productoId()));
        var seleccion = instalaciones.getSelectionModel().selectedItemProperty();
        verProducto.disableProperty().unbind();
        verProducto.disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(() -> seleccion.get() == null || seleccion.get().productoId() == 0, seleccion));
        Button elegir = vista.elemento("elegirProducto");
        Button quitar = vista.elemento("quitarProducto");
        Ui.visibilidad(elegir, editable);
        Ui.visibilidad(quitar, editable);
        if (editable) {
            seleccion(instalaciones, elegir, i -> consultar(() -> servicio.listar(Categoria.SOFTWARE), productos -> elegirProducto(i, productos)));
            seleccion(instalaciones, quitar, i -> {
                if (i.productoId() != 0 && confirmar("¿Quitar el producto asociado a esta instalación?"))
                    guardar(() -> servicio.vincularProducto(i.software().swId(), null));
            });
            Button vincular = vista.elemento("vincularInstalacion");
            vincular.setOnAction(e -> consultar(servicio::instalaciones, filas -> elegirInstalacion(fichaActual, filas)));
            seleccion(instalaciones, vista.elemento("desvincularInstalacion"), i -> {
                if (confirmar("¿Desvincular «" + i + "» del servicio?"))
                    guardar(() -> servicio.guardarInstalacion(id, i.software().swId(), false));
            });
        }
    }

    private void configurarIncidencias() {
        vista.columna("colActivoIncidencia", (Incidencia i) -> i.instalacion().equipo());
        vista.columna("colSoftwareIncidencia", (Incidencia i) -> i.instalacion().software().nombre());
        vista.columna("colHallazgoId", Incidencia::hallazgoId);
        vista.columna("colCve", Incidencia::cve);
        vista.columna("colTitulo", Incidencia::titulo);
        vista.columna("colMitigacion", Incidencia::estado);
        vista.columna("colTicketId", Incidencia::ticketId);
        vista.columna("colEstadoTicket", Incidencia::estadoTicket);
        ColumnasUniformes.configurar(incidencias);
        Button abrirHallazgo = vista.elemento("verHallazgo");
        seleccion(incidencias, abrirHallazgo, this::abrirHallazgo);
        Button abrirTicket = vista.elemento("verTicket");
        var seleccion = incidencias.getSelectionModel().selectedItemProperty();
        abrirTicket.disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(() -> seleccion.get() == null || seleccion.get().ticketId() == null, seleccion));
        abrirTicket.setOnAction(e -> TicketsView.mostrar(escena, seleccion.get().ticketId()));
        Ui.alHacerDobleClic(incidencias, () -> {
            if (abrirTicket.isDisabled()) abrirHallazgo.fire();
            else abrirTicket.fire();
        });
    }

    private void abrirHallazgo(Incidencia incidencia) {
        VulnerabilidadesView.mostrar(escena.getWindow(), incidencia.instalacion().software(), incidencia.hallazgoId());
    }

    private void elegirInstalacion(Ficha ficha, List<Instalacion> instalaciones) {
        var existentes = ficha.instalaciones().stream().map(i -> i.software().swId()).collect(java.util.stream.Collectors.toSet());
        var nuevas = instalaciones.stream().filter(i -> !existentes.contains(i.software().swId())).toList();
        if (nuevas.isEmpty()) {
            aviso.setText("No hay instalaciones disponibles para vincular.");
            return;
        }
        ChoiceDialog<Instalacion> dialogo = new ChoiceDialog<>(nuevas.getFirst(), nuevas);
        dialogo.initOwner(escena.getWindow());
        dialogo.setTitle("Vincular instalación");
        dialogo.setHeaderText("Selecciona la instalación que soporta el servicio");
        Ui.tema(dialogo.getDialogPane(), escena.getWindow());
        dialogo.showAndWait().ifPresent(i -> guardar(() -> servicio.guardarInstalacion(id, i.software().swId(), true)));
    }

    private void elegirProducto(Instalacion instalacion, List<ActivoEmpresa> productos) {
        if (productos.isEmpty()) {
            aviso.setText("No hay fichas de producto disponibles.");
            return;
        }
        ActivoEmpresa actual = productos.stream().filter(p -> p.id() == instalacion.productoId()).findFirst().orElse(null);
        ChoiceDialog<ActivoEmpresa> dialogo = new ChoiceDialog<>(actual, productos);
        dialogo.initOwner(escena.getWindow());
        dialogo.setTitle("Producto de la instalación");
        dialogo.setHeaderText("Selecciona el producto del catálogo");
        Ui.tema(dialogo.getDialogPane(), escena.getWindow());
        dialogo.showAndWait().ifPresent(p -> guardar(() -> servicio.vincularProducto(instalacion.software().swId(), p.id())));
    }

    private record Opcion(TipoRelacion tipo, boolean directa) {
        @Override
        public String toString() {
            return tipo.etiqueta(directa);
        }
    }

    private void vincular(Ficha ficha, List<ActivoEmpresa> catalogo) {
        ActivoEmpresa actual = ficha.activo();
        List<ActivoEmpresa> candidatos = catalogo.stream().filter(a -> a.id() != id && !opciones(ficha, a).isEmpty()).toList();
        if (candidatos.isEmpty()) {
            aviso.setText("No hay activos con relaciones disponibles para esta ficha.");
            return;
        }
        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.initOwner(escena.getWindow());
        dialogo.setTitle("Vincular activo");
        VistaFxml<GridPane> formulario = VistaFxml.cargar("vincular-activo-form.fxml");
        ComboBox<ActivoEmpresa> activo = formulario.elemento("activo");
        activo.getItems().setAll(candidatos);
        ComboBox<Opcion> tipo = formulario.elemento("tipo");
        activo.valueProperty().addListener((obs, anterior, nuevo) -> {
            tipo.getItems().setAll(opciones(ficha, nuevo));
            tipo.getSelectionModel().selectFirst();
        });
        activo.getSelectionModel().selectFirst();
        dialogo.getDialogPane().setContent(formulario.raiz());
        dialogo.getDialogPane().getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
        Ui.tema(dialogo.getDialogPane(), escena.getWindow());
        if (dialogo.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        ActivoEmpresa otro = activo.getValue();
        Opcion opcion = tipo.getValue();
        guardar(() -> servicio.vincular(opcion.directa() ? actual : otro, opcion.tipo(), opcion.directa() ? otro : actual));
    }

    private List<Opcion> opciones(Ficha ficha, ActivoEmpresa otro) {
        List<Opcion> opciones = new ArrayList<>();
        for (TipoRelacion tipo : TipoRelacion.values()) {
            if (tipo.admite(ficha.activo().categoria(), otro.categoria()) && ficha.relaciones().stream().noneMatch(r -> r.tipo() == tipo && r.origenId() == id && r.destinoId() == otro.id()))
                opciones.add(new Opcion(tipo, true));
            if (tipo.admite(otro.categoria(), ficha.activo().categoria()) && ficha.relaciones().stream().noneMatch(r -> r.tipo() == tipo && r.origenId() == otro.id() && r.destinoId() == id))
                opciones.add(new Opcion(tipo, false));
        }
        return opciones;
    }

    private boolean confirmar(String mensaje) {
        Alert alerta = new Alert(Alert.AlertType.CONFIRMATION, mensaje, ButtonType.OK, ButtonType.CANCEL);
        alerta.initOwner(escena.getWindow());
        alerta.setTitle("Desvincular");
        alerta.setHeaderText(null);
        Ui.temaEliminacion(alerta.getDialogPane(), escena.getWindow());
        return alerta.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private void guardar(Runnable operacion) {
        consultar(() -> {
            operacion.run();
            return null;
        }, ignorado -> actualizar());
    }

    private <T> void consultar(Supplier<T> tarea, Consumer<T> fin) {
        if (ocupado.get()) return;
        ocupado.set(true);
        aviso.setText("Procesando…");
        Ui.tarea(tarea, datos -> {
            ocupado.set(false);
            aviso.setText("");
            if (escena.getRoot() == vista.raiz()) fin.accept(datos);
        }, ex -> {
            ocupado.set(false);
            aviso.setText(ex.getMessage());
        });
    }

    private static void valor(Label etiqueta, Object dato) {
        String texto = Objects.toString(dato, "");
        etiqueta.setText(texto.isBlank() ? "—" : texto);
    }

    private static <T> void cargarFilas(TableView<T> tabla, List<T> filas) {
        tabla.getSelectionModel().clearSelection();
        tabla.getSortOrder().clear();
        tabla.getItems().setAll(filas);
    }

    private static <T> void seleccion(TableView<T> tabla, Button boton, Consumer<T> manejador) {
        boton.setOnAction(e -> manejador.accept(tabla.getSelectionModel().getSelectedItem()));
        boton.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());
    }
}
