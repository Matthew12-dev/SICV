package com.demo.VulnTrack;

import com.demo.VulnTrack.service.ITicketService;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.util.*;
import java.util.function.*;

public final class TicketsController {
    public TicketsController(ITicketService service) {
        this.service = java.util.Objects.requireNonNull(service);
    }

    @FXML
    private BorderPane raiz;
    @FXML
    private Button atras, adelante, aceptar, rechazar, reasignar, cancelar, informe, validar, devolver, reabrir;
    @FXML
    private Button detalle, adjuntos, software, eliminar, equipo;
    @FXML
    private TableView<Ticket> tabla;
    @FXML
    private TableColumn<Ticket, String> colTicket, colHallazgo, colActivo, colSoftware, colVulnerabilidad;
    @FXML
    private TableColumn<Ticket, String> colTecnico, colEspecialista, colEstado, colPrioridad, colFecha;
    @FXML
    private TextField buscar;
    @FXML
    private Label aviso;
    private final ITicketService service;
    private final Map<String, Button> botones = new LinkedHashMap<>();
    private boolean ocupado;
    private Long ticketInicial;

    @FXML
    private void initialize() {
        VistaFxml.columna(colTicket, Ticket::id);
        VistaFxml.columna(colHallazgo, Ticket::hallazgoId);
        VistaFxml.columna(colActivo, Ticket::activo);
        VistaFxml.columna(colSoftware, Ticket::software);
        VistaFxml.columna(colVulnerabilidad, Ticket::vulnerabilidad);
        VistaFxml.columna(colTecnico, Ticket::tecnico);
        VistaFxml.columna(colEspecialista, Ticket::especialista);
        VistaFxml.columna(colEstado, Ticket::estado);
        VistaFxml.columna(colPrioridad, Ticket::prioridad);
        VistaFxml.columna(colFecha, Ticket::fechaObjetivo);
        ColumnasUniformes.configurar(tabla);
        registrarAccion("ACEPTAR", aceptar);
        registrarAccion("RECHAZAR", rechazar);
        registrarAccion("REASIGNAR", reasignar);
        registrarAccion("CANCELAR", cancelar);
        registrarAccion("INFORME", informe);
        registrarAccion("VALIDAR", validar);
        registrarAccion("DEVOLVER", devolver);
        registrarAccion("REABRIR", reabrir);
        registrarAccion("DETALLE", detalle);
        registrarAccion("ADJUNTOS", adjuntos);
        registrarAccion("SOFTWARE", software);
        Ui.alHacerDobleClic(tabla, detalle::fire);
        eliminar.setOnAction(e -> eliminarSeleccionado());
        botones.put("ELIMINAR", eliminar);
        registrarAccion("EQUIPO", equipo);
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> permisos());
        buscar.textProperty().addListener((o, a, n) -> filtrar());
        permisos();
    }

    private List<Ticket> datos = List.of();

    public void configurar() {
        actualizar();
    }

    void enfocar(long id) {
        ticketInicial = id;
    }

    public void configurarNavegacion(NavegacionVistas nav) {
        nav.configurarBotones(atras, adelante);
    }

    @FXML
    private void actualizar() {
        ejecutar(service::listar, lista -> {
            datos = lista;
            filtrar();
            aviso.setText(lista.size() + " tickets visibles");
            if (ticketInicial != null) {
                tabla.getItems().stream().filter(t -> t.id() == ticketInicial).findFirst().ifPresent(t -> {
                    tabla.getSelectionModel().select(t);
                    tabla.scrollTo(t);
                });
                ticketInicial = null;
            }
        });
    }

    private void filtrar() {
        String f = buscar.getText() == null ? "" : buscar.getText().toLowerCase(Locale.ROOT);
        tabla.getItems().setAll(datos.stream().filter(t -> (t + " " + t.activo() + " " + t.software() + " " + t.tecnico() + " " + t.especialista()).toLowerCase(Locale.ROOT).contains(f)).toList());
    }

    private void permisos() {
        Ticket t = tabla.getSelectionModel().getSelectedItem();
        Rol rol = Sesion.actual() == null ? Rol.USUARIO : Sesion.actual().rol();
        for (var e : botones.entrySet()) {
            String a = e.getKey();
            boolean permitido = t != null;
            if (Set.of("ACEPTAR", "RECHAZAR").contains(a))
                permitido &= rol == Rol.ESPECIALISTA && t != null && t.especialistaId() == Sesion.exigir().id() && t.estado().equals("PENDIENTE");
            if (a.equals("INFORME"))
                permitido &= rol == Rol.ESPECIALISTA && t != null && t.estado().equals("EN_ATENCION");
            if (Set.of("VALIDAR", "DEVOLVER").contains(a))
                permitido &= rol == Rol.TECNICO && t != null && t.estado().equals("PENDIENTE_VALIDACION");
            if (a.equals("REABRIR")) permitido &= rol == Rol.TECNICO && t != null && t.estado().equals("CERRADO");
            if (Set.of("REASIGNAR", "CANCELAR").contains(a))
                permitido &= rol == Rol.TECNICO && t != null && Set.of("PENDIENTE", "EN_ATENCION", "RECHAZADO").contains(t.estado());
            if (a.equals("ELIMINAR")) permitido = puedeEliminar(t);
            if (a.equals("EQUIPO"))
                permitido = puedeEliminar(t) && Set.of("PENDIENTE", "EN_ATENCION", "PENDIENTE_VALIDACION").contains(t.estado());
            e.getValue().setDisable(!permitido || ocupado);
        }
    }

    private boolean puedeEliminar(Ticket ticket) {
        Cuenta cuenta = Sesion.actual();
        return ticket != null && cuenta != null && cuenta.rol() == Rol.TECNICO && cuenta.id() == ticket.tecnicoId();
    }

    private void eliminarSeleccionado() {
        Ticket ticket = tabla.getSelectionModel().getSelectedItem();
        if (ocupado || !puedeEliminar(ticket)) return;
        var propietario = raiz.getScene().getWindow();
        Alert confirmacion = new Alert(Alert.AlertType.CONFIRMATION, "Se eliminarán también los informes, los archivos adjuntos y el historial del ticket.", ButtonType.OK, ButtonType.CANCEL);
        confirmacion.initOwner(propietario);
        confirmacion.setTitle("Eliminar ticket");
        confirmacion.setHeaderText("¿Eliminar definitivamente el ticket #" + ticket.id() + "?");
        Ui.temaEliminacion(confirmacion.getDialogPane(), propietario);
        Button confirmar = (Button) confirmacion.getDialogPane().lookupButton(ButtonType.OK);
        confirmar.setText("Eliminar ticket");
        confirmar.setDefaultButton(false);
        ((Button) confirmacion.getDialogPane().lookupButton(ButtonType.CANCEL)).setDefaultButton(true);
        if (confirmacion.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

        ejecutar(() -> {
            service.eliminar(ticket.id());
            return ticket.id();
        }, id -> {
            datos = datos.stream().filter(t -> t.id() != id).toList();
            filtrar();
            aviso.setText("Ticket #" + id + " eliminado.");
        });
    }

    private void accion(String accion) {
        Ticket t = tabla.getSelectionModel().getSelectedItem();
        if (t == null || ocupado) return;
        if (accion.equals("INFORME")) {
            InformeForm.mostrar(raiz.getScene().getWindow(), t, this::actualizar);
            return;
        }
        if (accion.equals("REASIGNAR")) {
            TicketDialog.reasignar(raiz.getScene().getWindow(), t, this::actualizar);
            return;
        }
        if (accion.equals("EQUIPO")) {
            TicketDialog.equipo(raiz.getScene().getWindow(), t, service, this::actualizar);
            return;
        }
        if (accion.equals("DETALLE")) {
            ejecutar(() -> service.detalle(t.id()), texto -> {
                Dialog<Void> d = new Dialog<>();
                d.initOwner(raiz.getScene().getWindow());
                d.setTitle(t.toString());
                TextArea area = Ui.detalleTexto("Solicitud: " + t.descripcion() + "\n\n" + texto);
                area.setPrefSize(750, 550);
                d.getDialogPane().setContent(area);
                d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
                Ui.tema(d.getDialogPane(), raiz.getScene().getWindow());
                d.showAndWait();
            });
            return;
        }
        if (accion.equals("SOFTWARE")) {
            ejecutar(() -> service.software(t.id()), sw -> VulnerabilidadesView.mostrar(raiz.getScene().getWindow(), sw));
            return;
        }
        if (accion.equals("ADJUNTOS")) {
            ejecutar(() -> service.adjuntos(t.id()), adjuntos -> {
                if (adjuntos.isEmpty()) {
                    aviso.setText("El ticket no tiene archivos adjuntos.");
                    return;
                }
                ChoiceDialog<Long> d = new ChoiceDialog<>(adjuntos.keySet().iterator().next(), adjuntos.keySet());
                d.initOwner(raiz.getScene().getWindow());
                d.setHeaderText(adjuntos.toString());
                Ui.tema(d.getDialogPane(), raiz.getScene().getWindow());
                Ui.colorBoton(d.getDialogPane().lookupButton(ButtonType.OK), "boton-azul");
                d.showAndWait().ifPresent(id -> {
                    FileChooser fc = new FileChooser();
                    fc.setInitialFileName(adjuntos.get(id));
                    java.io.File f = fc.showSaveDialog(raiz.getScene().getWindow());
                    if (f != null) ejecutar(() -> {
                        try {
                            java.nio.file.Files.write(f.toPath(), service.descargar(t.id(), id));
                            return true;
                        } catch (java.io.IOException ex) {
                            throw new IllegalArgumentException("No se pudo guardar el archivo.", ex);
                        }
                    }, r -> aviso.setText("Evidencia guardada."));
                });
            });
            return;
        }
        String comentario = Ui.comentario(raiz.getScene().getWindow(), accion + " · Ticket #" + t.id());
        if (comentario != null) ejecutar(() -> {
            service.transicion(t.id(), accion, comentario, null);
            return true;
        }, r -> actualizar());
    }

    private <T> void ejecutar(Supplier<T> accion, Consumer<T> fin) {
        if (ocupado) return;
        ocupado = true;
        tabla.setDisable(true);
        permisos();
        aviso.setText("Procesando…");
        Ui.tarea(accion, r -> {
            ocupado = false;
            tabla.setDisable(false);
            fin.accept(r);
            permisos();
        }, ex -> {
            ocupado = false;
            tabla.setDisable(false);
            aviso.setText(ex.getMessage());
            permisos();
        });
    }

    private void registrarAccion(String codigo, Button boton) {
        boton.setOnAction(e -> accion(codigo));
        botones.put(codigo, boton);
    }
}
