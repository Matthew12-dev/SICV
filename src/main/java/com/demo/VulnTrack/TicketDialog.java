package com.demo.VulnTrack;

import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.service.ITicketService;

import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;

import java.time.LocalDate;
import java.util.*;

public final class TicketDialog {
    private record Opcion(Cuenta cuenta, int carga) {
        public String toString() {
            return cuenta + " · " + carga + " tickets activos";
        }
    }

    private TicketDialog() {
    }

    public static void crear(Window owner, long hallazgo, Runnable fin) {
        ITicketService service = AppContext.getInstance().getTicketService();
        Ui.tarea(() -> service.especialistas(hallazgo).stream().map(c -> new Opcion(c, service.carga(c.id()))).toList(), opciones -> {
            if (opciones.isEmpty()) {
                Ui.error(owner, new IllegalArgumentException("No hay especialistas activos. El gestor debe crear o activar una cuenta de Especialista."));
                return;
            }
            Dialog<Void> d = new Dialog<>();
            d.initOwner(owner);
            d.setTitle("Solicitar mitigación · V-ID " + hallazgo);
            VistaFxml<GridPane> formulario = VistaFxml.cargar("ticket-form.fxml");
            GridPane g = formulario.raiz();
            ComboBox<Opcion> especialista = formulario.elemento("especialista");
            especialista.getItems().setAll(opciones);
            ComboBox<String> prioridad = formulario.elemento("prioridad");
            prioridad.getItems().setAll("BAJA", "MEDIA", "ALTA", "URGENTE");
            prioridad.setValue("MEDIA");
            DatePicker objetivo = formulario.elemento("objetivo");
            objetivo.setValue(LocalDate.now().plusDays(7));
            TextArea descripcion = formulario.elemento("descripcion");
            Label error = formulario.elemento("error");
            d.getDialogPane().setContent(g);
            d.getDialogPane().getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
            Ui.tema(d.getDialogPane(), owner);
            Ui.protegerEscritura(d);
            d.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
                e.consume();
                if (especialista.getValue() == null) {
                    error.setText("Selecciona especialista.");
                    return;
                }
                long id = especialista.getValue().cuenta().id();
                String texto = descripcion.getText(), pri = prioridad.getValue();
                LocalDate fecha = objetivo.getValue();
                g.setDisable(true);
                d.getDialogPane().lookupButton(ButtonType.OK).setDisable(true);
                Ui.tarea(() -> service.crear(hallazgo, id, texto, pri, fecha), r -> {
                    Ui.finalizarEscritura(d);
                    fin.run();
                }, ex -> {
                    g.setDisable(false);
                    d.getDialogPane().lookupButton(ButtonType.OK).setDisable(false);
                    error.setText(ex.getMessage());
                });
            });
            d.showAndWait();
        }, ex -> Ui.error(owner, ex));
    }

    public static void reasignar(Window owner, Ticket ticket, Runnable fin) {
        ITicketService service = AppContext.getInstance().getTicketService();
        Ui.tarea(() -> service.especialistas(ticket.hallazgoId()), lista -> {
            ChoiceDialog<Cuenta> d = new ChoiceDialog<>(null, lista);
            d.initOwner(owner);
            d.setTitle("Reasignar ticket");
            d.setHeaderText("Selecciona el nuevo especialista");
            Ui.tema(d.getDialogPane(), owner);
            d.showAndWait().ifPresent(c -> {
                String comentario = Ui.comentario(owner, "Motivo de reasignación");
                if (comentario != null) Ui.tarea(() -> {
                    service.transicion(ticket.id(), "REASIGNAR", comentario, c.id());
                    return true;
                }, r -> fin.run(), ex -> Ui.error(owner, ex));
            });
        }, ex -> Ui.error(owner, ex));
    }

    public static void equipo(Window propietario, Ticket ticket, ITicketService servicio, Runnable fin) {
        Ui.tarea(() -> {
            Map<Long, Cuenta> opciones = new LinkedHashMap<>();
            Set<Long> actual = new LinkedHashSet<>();
            for (Cuenta cuenta : servicio.equipo(ticket.id())) {
                actual.add(cuenta.id());
                opciones.put(cuenta.id(), cuenta);
            }
            for (Cuenta cuenta : servicio.especialistas(ticket.hallazgoId())) opciones.putIfAbsent(cuenta.id(), cuenta);
            return new OpcionesEquipo(List.copyOf(opciones.values()), Set.copyOf(actual));
        }, opciones -> {
            Dialog<Void> dialogo = new Dialog<>();
            dialogo.initOwner(propietario);
            dialogo.setTitle("Equipo de atención · Ticket #" + ticket.id());
            Set<Long> seleccion = new LinkedHashSet<>(opciones.actual());
            VistaFxml<VBox> formulario = VistaFxml.cargar("equipo-ticket-form.fxml");
            VBox campos = formulario.elemento("campos");
            for (Cuenta cuenta : opciones.cuentas()) {
                boolean principal = cuenta.id() == ticket.especialistaId();
                CheckBox opcion = new CheckBox(cuenta.nombre() + (principal ? " · Principal" : " · " + cuenta.especialidad()));
                opcion.setSelected(seleccion.contains(cuenta.id()));
                opcion.setDisable(principal);
                opcion.selectedProperty().addListener((obs, anterior, marcado) -> {
                    if (marcado) seleccion.add(cuenta.id());
                    else seleccion.remove(cuenta.id());
                });
                campos.getChildren().add(opcion);
            }
            Label error = formulario.elemento("error");
            dialogo.getDialogPane().setContent(formulario.raiz());
            dialogo.getDialogPane().getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
            Ui.tema(dialogo.getDialogPane(), propietario);
            Ui.protegerEscritura(dialogo);
            Button guardar = (Button) dialogo.getDialogPane().lookupButton(ButtonType.OK);
            guardar.setText("Guardar equipo");
            guardar.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
                e.consume();
                Set<Long> equipo = Set.copyOf(seleccion);
                campos.setDisable(true);
                guardar.setDisable(true);
                Ui.tarea(() -> {
                    servicio.guardarEquipo(ticket.id(), opciones.actual(), equipo);
                    return true;
                }, r -> {
                    Ui.finalizarEscritura(dialogo);
                    fin.run();
                }, ex -> {
                    campos.setDisable(false);
                    guardar.setDisable(false);
                    error.setText(ex.getMessage());
                });
            });
            dialogo.showAndWait();
        }, ex -> Ui.error(propietario, ex));
    }

    private record OpcionesEquipo(List<Cuenta> cuentas, Set<Long> actual) {
    }
}
