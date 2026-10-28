package com.demo.demotest;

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
    @FXML private BorderPane raiz;
    @FXML private HBox herramientas;
    @FXML private Label aviso;
    @FXML private TextField buscar;
    @FXML private CheckBox modoOscuro;
    @FXML private TableView<Activo> tabla;
    @FXML private TableColumn<Activo, String> columnaId;
    @FXML private TableColumn<Activo, String> columnaHostname;
    @FXML private TableColumn<Activo, String> columnaIp;
    @FXML private TableColumn<Activo, String> columnaTipo;
    @FXML private TableColumn<Activo, String> columnaResponsable;
    private final ObservableList<Activo> activos = FXCollections.observableArrayList();
    private InventarioService service;

    @FXML private void initialize() {
        configurarColumna(columnaId, activo -> Long.toString(activo.id()));
        configurarColumna(columnaHostname, Activo::hostname);
        configurarColumna(columnaIp, Activo::direccionIp);
        configurarColumna(columnaTipo, activo -> activo.tipo().name());
        configurarColumna(columnaResponsable, Activo::responsable);
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        FilteredList<Activo> filtrados = new FilteredList<>(activos);
        buscar.textProperty().addListener((observable, anterior, nuevo) -> {
            String texto = nuevo.strip().toLowerCase(Locale.ROOT);
            filtrados.setPredicate(activo -> (activo.hostname() + " " + activo.direccionIp()
                    + " " + activo.tipo() + " " + activo.responsable()).toLowerCase(Locale.ROOT).contains(texto));
        });
        SortedList<Activo> ordenados = new SortedList<>(filtrados);
        ordenados.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenados);
    }

    public void configurar(InventarioService service) {
        this.service = Objects.requireNonNull(service);
        actualizar();
    }

    @FXML private void agregarActivo() {
        new AgregarActivo(raiz.getScene().getWindow(), service).showAndWait().ifPresent(activos::add);
    }

    @FXML private void cambiarTema() {
        raiz.getStyleClass().remove("modo-oscuro");
        if (modoOscuro.isSelected()) raiz.getStyleClass().add("modo-oscuro");
    }

    @FXML private void actualizar() {
        if (service == null) return;
        herramientas.setDisable(true);
        aviso.setText("Consultando inventario en SQL Server…");
        Task<List<Activo>> tarea = new Task<>() {
            @Override protected List<Activo> call() { return service.listar(); }
        };
        tarea.setOnSucceeded(evento -> {
            activos.setAll(tarea.getValue());
            herramientas.setDisable(false);
            aviso.setText("SQL Server · DemoTest · Inventario · " + activos.size() + " activos");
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
