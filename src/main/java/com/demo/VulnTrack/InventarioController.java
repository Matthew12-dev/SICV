package com.demo.VulnTrack;
import com.demo.VulnTrack.service.IInventarioService;


import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

public final class InventarioController {
 public InventarioController(IInventarioService service){this.service=java.util.Objects.requireNonNull(service);}

    @FXML private BorderPane raiz;
    @FXML private HBox herramientas;
    @FXML private Button atras;
    @FXML private Button adelante;
    @FXML private Label aviso;
    @FXML private TextField buscar;
    @FXML private CheckBox modoOscuro;
    @FXML private TableView<Activo> tabla;
    @FXML private TableColumn<Activo, String> columnaId;
    @FXML private TableColumn<Activo, String> columnaHostname;
    @FXML private TableColumn<Activo, String> columnaIp;
    @FXML private TableColumn<Activo, String> columnaTipo;
    @FXML private TableColumn<Activo, String> columnaResponsable;
    @FXML private TableColumn<Activo, String> columnaMac;
    @FXML private TableColumn<Activo, String> columnaSerial;
    @FXML private TableColumn<Activo, String> columnaArea;
    @FXML private TableColumn<Activo, String> columnaAreaId;
    @FXML private Button verSoftwares;
    @FXML private Button agregar;
    @FXML private Button editar;
    @FXML private Button eliminar;
    private final ObservableList<Activo> activos = FXCollections.observableArrayList();
    private IInventarioService service;
    private boolean configurado;

    @FXML private void initialize() {
        if (Seguridad.es(Rol.USUARIO)) for (Button boton : List.of(agregar, editar, eliminar)) {
            boton.setVisible(false); boton.setManaged(false);
        }
        configurarColumna(columnaId, activo -> Long.toString(activo.id()));
        configurarColumna(columnaHostname, Activo::hostname);
        configurarColumna(columnaIp, Activo::direccionIp);
        configurarColumna(columnaTipo, activo -> activo.tipo().toString());
        configurarColumna(columnaResponsable, Activo::responsable);
        configurarColumna(columnaMac, Activo::direccionMac);
        configurarColumna(columnaSerial, Activo::serial);
        configurarColumna(columnaArea, Activo::area);
        configurarColumna(columnaAreaId, Activo::areaId);
        verSoftwares.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());
        agregar.setDisable(!Seguridad.es(Rol.TECNICO));
        editar.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull().or(new javafx.beans.property.SimpleBooleanProperty(!Seguridad.es(Rol.TECNICO))));
        eliminar.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull().or(new javafx.beans.property.SimpleBooleanProperty(!Seguridad.es(Rol.TECNICO))));
        tabla.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        FilteredList<Activo> filtrados = new FilteredList<>(activos);
        buscar.textProperty().addListener((observable, anterior, nuevo) -> {
            String texto = nuevo.strip().toLowerCase(Locale.ROOT);
            filtrados.setPredicate(activo -> (activo.hostname() + " " + activo.direccionIp()
                    + " " + activo.tipo() + " " + activo.responsable() + " " + activo.direccionMac()
                    + " " + activo.serial() + " " + activo.area() + " " + activo.areaId()).toLowerCase(Locale.ROOT).contains(texto));
        });
        SortedList<Activo> ordenados = new SortedList<>(filtrados);
        ordenados.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenados);
        tabla.setRowFactory(vista -> {
            TableRow<Activo> fila = new TableRow<>();
            fila.setOnMouseClicked(evento -> {
                if (evento.getButton() == javafx.scene.input.MouseButton.PRIMARY
                        && evento.getClickCount() == 2 && !fila.isEmpty() && !herramientas.isDisabled()) {
                    tabla.getSelectionModel().select(fila.getItem());
                    verSoftwares.fire(); evento.consume();
                }
            });
            return fila;
        });
        tabla.setOnKeyPressed(evento -> {
            if (evento.getCode() == javafx.scene.input.KeyCode.ENTER && !herramientas.isDisabled()
                    && tabla.getSelectionModel().getSelectedItem() != null) {
                verSoftwares.fire(); evento.consume();
            }
        });
    }

    public void configurarNavegacion(NavegacionVistas navegacion) {
        navegacion.configurarBotones(atras, adelante);
        raiz.getProperties().put("alMostrar", (Runnable)this::actualizar);
    }

    public void configurar(IInventarioService service) {
        this.service = Objects.requireNonNull(service);
        configurado = true;
        actualizar();
    }

    @FXML private void agregarActivo() {
        new AgregarActivo(raiz.getScene().getWindow(), service).showAndWait().ifPresent(a -> {
            activos.add(a);
            mostrarCantidad();
        });
    }

    @FXML private void verSoftwares() {
        Activo seleccionado = tabla.getSelectionModel().getSelectedItem();
        if (seleccionado != null) SoftwaresView.mostrar(raiz.getScene().getWindow(), seleccionado);
    }

    @FXML private void editarActivo() {
        Activo seleccionado = tabla.getSelectionModel().getSelectedItem();
        if (seleccionado == null) return;
        EditarActivo.crear(raiz.getScene().getWindow(), service, seleccionado).showAndWait().ifPresent(a -> {
            int indice = activos.indexOf(seleccionado);
            if (indice >= 0) activos.set(indice, a);
            mostrarCantidad();
        });
    }

    @FXML private void eliminarActivo() {
        Activo seleccionado = tabla.getSelectionModel().getSelectedItem();
        if (seleccionado == null) return;
        Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION,
                "¿Eliminar el activo «" + seleccionado.hostname() + "» (" + seleccionado.direccionIp() + ")?",
                ButtonType.OK, ButtonType.CANCEL);
        confirmacion.initOwner(raiz.getScene().getWindow());
        confirmacion.setTitle("Eliminar activo");
        confirmacion.setHeaderText("Esta acción eliminará el registro del inventario.");
        Ui.temaEliminacion(confirmacion.getDialogPane(),raiz.getScene().getWindow());
        if (confirmacion.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        herramientas.setDisable(true);
        tabla.setDisable(true);
        aviso.setText("Eliminando activo…");
        Task<Void> tarea = new Task<>() {
            @Override protected Void call() { service.eliminar(seleccionado.id()); return null; }
        };
        tarea.setOnSucceeded(e -> {
            activos.remove(seleccionado);
            herramientas.setDisable(false); tabla.setDisable(false);
            mostrarCantidad();
        });
        tarea.setOnFailed(e -> {
            herramientas.setDisable(false); tabla.setDisable(false);
            aviso.setText(tarea.getException().getMessage());
        });
        Thread hilo = new Thread(tarea, "eliminar-activo-sql");
        hilo.setDaemon(true); hilo.start();
    }

    private void mostrarCantidad() {
        aviso.setText("Inventario · " + activos.size() + " activos");
    }

    @FXML private void cambiarTema() {
        raiz.getStyleClass().remove("modo-oscuro");
        if (modoOscuro.isSelected()) raiz.getStyleClass().add("modo-oscuro");
    }

    @FXML private void actualizar() {
        if (!configurado || service == null) return;
        herramientas.setDisable(true);
        aviso.setText("Consultando inventario en SQL Server…");
        Task<List<Activo>> tarea = new Task<>() {
            @Override protected List<Activo> call() { return service.listar(); }
        };
        tarea.setOnSucceeded(evento -> {
            activos.setAll(tarea.getValue());
            herramientas.setDisable(false);
            mostrarCantidad();
        });
        tarea.setOnFailed(evento -> {
            herramientas.setDisable(false);
            aviso.setText(tarea.getException().getMessage() + " Pulsa Actualizar para reintentar.");
        });
        Thread hilo = new Thread(tarea, "listar-inventario-sql");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void configurarColumna(TableColumn<Activo, String> columna, Function<Activo, String> valor) {
        columna.setCellValueFactory(celda -> new ReadOnlyStringWrapper(valor.apply(celda.getValue())));
    }
}
