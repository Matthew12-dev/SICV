package com.demo.VulnTrack;

import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.repository.ISoftwareRepository;
import com.demo.VulnTrack.service.ISoftwareService;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

public final class SoftwaresController {
    public SoftwaresController(ISoftwareService service) {
        this.service = java.util.Objects.requireNonNull(service);
    }

    @FXML
    private javafx.scene.layout.BorderPane raiz;
    @FXML
    private Label activo;
    @FXML
    private Label titulo;
    @FXML
    private Label descripcion;
    @FXML
    private Button atras;
    @FXML
    private Button adelante;
    @FXML
    private Label aviso;
    @FXML
    private TextField buscar;
    @FXML
    private Button actualizar;
    @FXML
    private TableView<Software> tabla;
    @FXML
    private TableColumn<Software, String> columnaId, columnaSwId, columnaCategoria, columnaNombre, columnaVersion, columnaEstado;
    private final ObservableList<Software> softwares = FXCollections.observableArrayList();
    @FXML
    private Button agregar, editar, eliminar, verVulnerabilidades;
    private final javafx.beans.property.BooleanProperty ocupado = new javafx.beans.property.SimpleBooleanProperty();
    private ISoftwareRepository repository;
    private ISoftwareService service;
    private long activoId;
    @FXML
    private ComboBox<String> categoria;

    @FXML
    private void initialize() {
        if (Seguridad.es(Rol.USUARIO)) for (Button boton : List.of(agregar, editar, eliminar)) {
            boton.setVisible(false);
            boton.setManaged(false);
        }
        verVulnerabilidades.disableProperty().bind(ocupado.or(tabla.getSelectionModel().selectedItemProperty().isNull()));
        actualizar.disableProperty().bind(ocupado);
        javafx.beans.property.BooleanProperty sinPermiso = new javafx.beans.property.SimpleBooleanProperty(!Seguridad.es(Rol.TECNICO));
        agregar.disableProperty().bind(ocupado.or(sinPermiso));
        editar.disableProperty().bind(ocupado.or(sinPermiso).or(tabla.getSelectionModel().selectedItemProperty().isNull()));
        eliminar.disableProperty().bind(ocupado.or(sinPermiso).or(tabla.getSelectionModel().selectedItemProperty().isNull()));
        tabla.disableProperty().bind(ocupado);
        columna(columnaId, s -> Long.toString(s.activoId()));
        columna(columnaSwId, s -> Long.toString(s.swId()));
        columna(columnaCategoria, s -> s.categoria().toString());
        columna(columnaNombre, Software::nombre);
        columna(columnaVersion, Software::version);
        columna(columnaEstado, Software::estado);
        ColumnasUniformes.configurar(tabla);
        Ui.alHacerDobleClic(tabla, verVulnerabilidades::fire);
        FilteredList<Software> filtrados = new FilteredList<>(softwares);
        categoria.getItems().add("Todas");
        for (CategoriaSoftware valor : CategoriaSoftware.values()) categoria.getItems().add(valor.toString());
        categoria.getSelectionModel().selectFirst();
        Runnable filtrar = () -> {
            String filtro = buscar.getText().strip().toLowerCase(Locale.ROOT);
            String seleccion = categoria.getValue();
            filtrados.setPredicate(s -> ("Todas".equals(seleccion) || s.categoria().toString().equals(seleccion)) && (s.activoId() + " " + s.swId() + " " + s.categoria() + " " + s.nombre() + " " + s.version() + " " + s.estado()).toLowerCase(Locale.ROOT).contains(filtro));
        };
        buscar.textProperty().addListener((o, anterior, texto) -> filtrar.run());
        categoria.valueProperty().addListener((o, anterior, valor) -> filtrar.run());
        SortedList<Software> ordenados = new SortedList<>(filtrados);
        ordenados.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenados);
    }

    public void configurarNavegacion(NavegacionVistas navegacion) {
        navegacion.configurarBotones(atras, adelante);
        raiz.getProperties().put("alMostrar", (Runnable) this::actualizar);
    }

    public void configurar(Activo seleccionado, ISoftwareRepository repository) {
        this.repository = Objects.requireNonNull(repository);
        this.service = AppContext.getInstance().getSoftwareService(repository);
        titulo.setText("VulnTrack · Software");
        descripcion.setText("Software y firmware inventariados para este activo.");
        activoId = seleccionado.id();
        activo.setText("Activo #" + activoId + " · " + seleccionado.hostname() + " · " + seleccionado.direccionRed());
        actualizar();
    }

    @FXML
    private void actualizar() {
        if (repository == null || actualizar.isDisabled()) return;
        ocupado.set(true);
        aviso.setText("Consultando instalaciones…");
        Task<List<Software>> tarea = new Task<>() {
            @Override
            protected List<Software> call() {
                return repository.listarPorActivo(activoId);
            }
        };
        tarea.setOnSucceeded(e -> {
            softwares.setAll(tarea.getValue());
            ocupado.set(false);
            mostrarCantidad();
        });
        tarea.setOnFailed(e -> {
            ocupado.set(false);
            aviso.setText(tarea.getException().getMessage());
        });
        Thread hilo = new Thread(tarea, "listar-softwares-sql");
        hilo.setDaemon(true);
        hilo.start();
    }

    @FXML
    private void verVulnerabilidades() {
        Software seleccionado = tabla.getSelectionModel().getSelectedItem();
        if (seleccionado != null && !ocupado.get())
            VulnerabilidadesView.mostrar(raiz.getScene().getWindow(), seleccionado);
    }

    @FXML
    private void agregarSoftware() {
        if (service == null || ocupado.get()) return;
        new SoftwareForm(raiz.getScene().getWindow(), service, activoId, null).showAndWait().ifPresent(this::aceptarGuardado);
    }

    @FXML
    private void editarSoftware() {
        Software seleccionado = tabla.getSelectionModel().getSelectedItem();
        if (seleccionado == null || ocupado.get()) return;
        new SoftwareForm(raiz.getScene().getWindow(), service, activoId, seleccionado).showAndWait().ifPresent(this::aceptarGuardado);
    }

    private void aceptarGuardado(Software nuevo) {
        int indice = -1;
        for (int i = 0; i < softwares.size(); i++)
            if (softwares.get(i).swId() == nuevo.swId()) {
                indice = i;
                break;
            }
        if (indice >= 0) softwares.set(indice, nuevo);
        else softwares.add(nuevo);
        buscar.clear();
        categoria.setValue("Todas");
        tabla.getSelectionModel().select(nuevo);
        tabla.scrollTo(nuevo);
        mostrarCantidad();
    }

    @FXML
    private void eliminarSoftware() {
        Software seleccionado = tabla.getSelectionModel().getSelectedItem();
        if (seleccionado == null || ocupado.get()) return;
        Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION, "¿Eliminar «" + seleccionado.nombre() + "» " + seleccionado.version() + " (SW-ID: " + seleccionado.swId() + ") de este activo?", ButtonType.OK, ButtonType.CANCEL);
        confirmacion.initOwner(raiz.getScene().getWindow());
        confirmacion.setTitle("Eliminar software");
        confirmacion.setHeaderText("Esta acción eliminará la instalación del inventario.");
        Ui.temaEliminacion(confirmacion.getDialogPane(), raiz.getScene().getWindow());
        if (confirmacion.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        eliminarConfirmado(seleccionado);
    }

    void eliminarConfirmado(Software seleccionado) {
        if (ocupado.get()) return;
        ocupado.set(true);
        aviso.setText("Eliminando instalación…");
        Task<Void> tarea = new Task<>() {
            @Override
            protected Void call() {
                service.eliminar(activoId, seleccionado.swId());
                return null;
            }
        };
        tarea.setOnSucceeded(e -> {
            softwares.removeIf(s -> s.swId() == seleccionado.swId());
            ocupado.set(false);
            mostrarCantidad();
        });
        tarea.setOnFailed(e -> {
            ocupado.set(false);
            aviso.setText(tarea.getException().getMessage());
        });
        Thread hilo = new Thread(tarea, "eliminar-software-sql");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void mostrarCantidad() {
        aviso.setText(softwares.isEmpty() ? "Este activo no tiene software inventariado." : softwares.size() + " instalaciones inventariadas");
    }

    private void columna(TableColumn<Software, String> columna, Function<Software, String> valor) {
        columna.setCellValueFactory(c -> new ReadOnlyStringWrapper(valor.apply(c.getValue())));
    }
}
