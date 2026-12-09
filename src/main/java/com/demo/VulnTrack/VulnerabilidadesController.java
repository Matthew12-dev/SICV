package com.demo.VulnTrack;

import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.repository.IVulnerabilidadRepository;
import com.demo.VulnTrack.service.CorreccionService;
import com.demo.VulnTrack.service.ICorreccionService;
import com.demo.VulnTrack.service.IVulnerabilidadService;

import javafx.beans.property.*;
import javafx.collections.*;
import javafx.collections.transformation.*;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;

import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.*;

public final class VulnerabilidadesController {
    public VulnerabilidadesController(IVulnerabilidadService service) {
        this.service = java.util.Objects.requireNonNull(service);
    }

    @FXML
    private BorderPane raiz;
    @FXML
    private Label contexto, aviso;
    @FXML
    private TextField buscar;
    @FXML
    private Button atras, adelante, agregar, editar, eliminar, actualizar, solicitarTicket, proponerCorreccion, revisarPropuestas;
    @FXML
    private TableView<Vulnerabilidad> tabla;
    @FXML
    private TableColumn<Vulnerabilidad, String> columnaId, columnaCve, columnaCwe, columnaTitulo, columnaSeveridad, columnaScore, columnaEstado, columnaFecha;
    private final ObservableList<Vulnerabilidad> datos = FXCollections.observableArrayList();
    private final BooleanProperty ocupado = new SimpleBooleanProperty();
    private IVulnerabilidadRepository repository;
    private IVulnerabilidadService service;
    private long swId;
    private Long hallazgoInicial;

    @FXML
    private void initialize() {
        if (Seguridad.es(Rol.USUARIO))
            for (Button boton : List.of(agregar, editar, eliminar, solicitarTicket, proponerCorreccion, revisarPropuestas)) {
                boton.setVisible(false);
                boton.setManaged(false);
            }
        BooleanProperty soloLectura = new SimpleBooleanProperty(!Seguridad.es(Rol.TECNICO, Rol.ESPECIALISTA));
        BooleanProperty noElimina = new SimpleBooleanProperty(!Seguridad.es(Rol.TECNICO));
        actualizar.disableProperty().bind(ocupado);
        agregar.disableProperty().bind(ocupado.or(soloLectura));
        editar.disableProperty().bind(ocupado.or(soloLectura).or(tabla.getSelectionModel().selectedItemProperty().isNull()));
        eliminar.disableProperty().bind(ocupado.or(noElimina).or(tabla.getSelectionModel().selectedItemProperty().isNull()));
        solicitarTicket.disableProperty().bind(ocupado.or(noElimina).or(tabla.getSelectionModel().selectedItemProperty().isNull()));
        proponerCorreccion.disableProperty().bind(ocupado.or(noElimina).or(tabla.getSelectionModel().selectedItemProperty().isNull()));
        revisarPropuestas.disableProperty().bind(ocupado.or(new SimpleBooleanProperty(!Seguridad.es(Rol.ESPECIALISTA))).or(tabla.getSelectionModel().selectedItemProperty().isNull()));
        tabla.disableProperty().bind(ocupado);
        columna(columnaId, v -> Long.toString(v.id()));
        columna(columnaCve, Vulnerabilidad::cve);
        columna(columnaCwe, Vulnerabilidad::cwe);
        columna(columnaTitulo, Vulnerabilidad::titulo);
        columna(columnaSeveridad, v -> v.severidad() == null ? "Sin evaluar" : v.severidad().toString());
        columna(columnaScore, v -> v.score() == null ? "Sin evaluación 4.0" : v.score().toPlainString());
        columna(columnaEstado, v -> v.estado().toString());
        columna(columnaFecha, v -> v.fechaDeteccion().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        ColumnasUniformes.configurar(tabla);
        Ui.alHacerDobleClic(tabla, this::abrirVulnerabilidad);
        FilteredList<Vulnerabilidad> filtrados = new FilteredList<>(datos);
        buscar.textProperty().addListener((o, a, n) -> {
            String f = n.strip().toLowerCase(Locale.ROOT);
            filtrados.setPredicate(v -> (v.id() + " " + v.cve() + " " + v.cwe() + " " + v.titulo() + " " + v.severidad() + " " + v.score() + " " + v.estado() + " " + v.fechaDeteccion()).toLowerCase(Locale.ROOT).contains(f));
        });
        SortedList<Vulnerabilidad> ordenados = new SortedList<>(filtrados);
        ordenados.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenados);
    }

    public void configurarNavegacion(NavegacionVistas nav) {
        nav.configurarBotones(atras, adelante);
        raiz.getProperties().put("alMostrar", (Runnable) this::actualizar);
    }

    void enfocar(long id) {
        hallazgoInicial = id;
    }

    public void configurar(Software software, IVulnerabilidadRepository repository) {
        this.repository = Objects.requireNonNull(repository);
        service = AppContext.getInstance().getVulnerabilidadService(repository);
        swId = software.swId();
        contexto.setText("Activo #" + software.activoId() + " · SW-ID: " + swId + " · " + software.nombre() + " · Versión " + software.version());
        actualizar();
    }

    @FXML
    private void actualizar() {
        if (repository == null || ocupado.get()) return;
        ejecutar(() -> repository.listar(swId), lista -> {
            datos.setAll(lista);
            cantidad();
            if (hallazgoInicial != null) {
                tabla.getItems().stream().filter(v -> v.id() == hallazgoInicial).findFirst().ifPresent(v -> {
                    tabla.getSelectionModel().select(v);
                    tabla.scrollTo(v);
                });
                hallazgoInicial = null;
            }
        }, "Consultando vulnerabilidades…");
    }

    @FXML
    private void solicitarTicket() {
        Vulnerabilidad v = tabla.getSelectionModel().getSelectedItem();
        if (v != null)
            TicketDialog.crear(raiz.getScene().getWindow(), v.id(), () -> aviso.setText("Ticket creado. Consulta su avance en Tickets."));
    }

    @FXML
    private void proponerCorreccion() {
        Vulnerabilidad v = tabla.getSelectionModel().getSelectedItem();
        if (v == null) return;
        String texto = Ui.comentario(raiz.getScene().getWindow(), "Proponer corrección del CVE");
        if (texto != null) ejecutar(() -> {
            AppContext.getInstance().getCorreccionService().proponer(v.id(), texto);
            return true;
        }, r -> aviso.setText("Propuesta registrada para revisión del Especialista."), "Registrando propuesta…");
    }

    @FXML
    private void revisarPropuestas() {
        Vulnerabilidad v = tabla.getSelectionModel().getSelectedItem();
        if (v == null) return;
        ICorreccionService service = AppContext.getInstance().getCorreccionService();
        ejecutar(() -> service.listar(v.id()), lista -> {
            ChoiceDialog<CorreccionService.Propuesta> d = new ChoiceDialog<>(lista.isEmpty() ? null : lista.getFirst(), lista);
            d.initOwner(raiz.getScene().getWindow());
            d.setHeaderText("Revisa y aplica la corrección con Editar; luego registra la resolución.");
            Ui.tema(d.getDialogPane(), raiz.getScene().getWindow());
            d.showAndWait().ifPresent(p -> {
                String res = Ui.comentario(raiz.getScene().getWindow(), p.texto() + " · Resolución");
                if (res != null) ejecutar(() -> {
                    service.resolver(v.id(), p.id(), res);
                    return true;
                }, r -> aviso.setText("Revisión registrada."), "Registrando revisión…");
            });
        }, "Consultando propuestas…");
    }

    @FXML
    private void agregar() {
        new VulnerabilidadForm(raiz.getScene().getWindow(), service, swId, null).showAndWait().ifPresent(this::guardado);
    }

    @FXML
    private void editar() {
        Vulnerabilidad v = tabla.getSelectionModel().getSelectedItem();
        if (v != null)
            new VulnerabilidadForm(raiz.getScene().getWindow(), service, swId, v).showAndWait().ifPresent(this::guardado);
    }

    private void abrirVulnerabilidad() {
        if (!editar.isDisabled()) {
            editar.fire();
            return;
        }
        Vulnerabilidad seleccionada = tabla.getSelectionModel().getSelectedItem();
        StringJoiner datosVisibles = new StringJoiner("\n");
        for (var columna : tabla.getVisibleLeafColumns()) {
            datosVisibles.add(columna.getText() + " · " + Objects.toString(columna.getCellData(seleccionada), ""));
        }
        Dialog<Void> dialogo = new Dialog<>();
        dialogo.initOwner(raiz.getScene().getWindow());
        dialogo.setTitle("Detalle de vulnerabilidad");
        dialogo.setResizable(true);
        dialogo.getDialogPane().setContent(Ui.detalleTexto(datosVisibles.toString()));
        dialogo.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        Ui.tema(dialogo.getDialogPane(), raiz.getScene().getWindow());
        dialogo.showAndWait();
    }

    private void guardado(Vulnerabilidad v) {
        datos.removeIf(a -> a.id() == v.id());
        datos.add(v);
        buscar.clear();
        tabla.getSelectionModel().select(v);
        tabla.scrollTo(v);
        cantidad();
    }

    @FXML
    private void eliminar() {
        Vulnerabilidad v = tabla.getSelectionModel().getSelectedItem();
        if (v == null) return;
        Alert alerta = new Alert(Alert.AlertType.CONFIRMATION, "¿Eliminar V-ID " + v.id() + " · " + v.titulo() + " de este software?", ButtonType.OK, ButtonType.CANCEL);
        alerta.initOwner(raiz.getScene().getWindow());
        alerta.setTitle("Eliminar vulnerabilidad");
        alerta.setHeaderText("Se eliminará el hallazgo de esta instalación.");
        Ui.temaEliminacion(alerta.getDialogPane(), raiz.getScene().getWindow());
        if (alerta.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) eliminarConfirmado(v);
    }

    void eliminarConfirmado(Vulnerabilidad v) {
        if (!ocupado.get()) ejecutar(() -> {
            service.eliminar(swId, v.id());
            return v;
        }, r -> {
            datos.removeIf(a -> a.id() == r.id());
            cantidad();
        }, "Eliminando vulnerabilidad…");
    }

    private <T> void ejecutar(Supplier<T> accion, Consumer<T> fin, String mensaje) {
        ocupado.set(true);
        aviso.setText(mensaje);
        Task<T> tarea = new Task<>() {
            protected T call() {
                return accion.get();
            }
        };
        tarea.setOnSucceeded(e -> {
            ocupado.set(false);
            fin.accept(tarea.getValue());
        });
        tarea.setOnFailed(e -> {
            ocupado.set(false);
            aviso.setText(tarea.getException().getMessage());
        });
        Thread hilo = new Thread(tarea, "vulnerabilidades-sql");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void cantidad() {
        aviso.setText(datos.isEmpty() ? "Este software no tiene vulnerabilidades registradas." : datos.size() + " vulnerabilidades registradas");
    }

    private void columna(TableColumn<Vulnerabilidad, String> c, Function<Vulnerabilidad, String> f) {
        c.setCellValueFactory(v -> new ReadOnlyStringWrapper(f.apply(v.getValue())));
    }
}
