package com.demo.VulnTrack;

import com.demo.VulnTrack.config.AppContext;

import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;

import java.time.LocalDate;
import java.nio.file.*;

public final class InformeForm {
    private InformeForm() {
    }

    public static void mostrar(Window owner, Ticket ticket, Runnable fin) {
        Dialog<Void> d = new Dialog<>();
        d.initOwner(owner);
        d.setResizable(true);
        d.setTitle("Informe de mitigación · Ticket #" + ticket.id());
        VistaFxml<ScrollPane> formulario = VistaFxml.cargar("informe-form.fxml");
        GridPane g = formulario.elemento("campos");
        Label contexto = formulario.elemento("contexto");
        contexto.setText("V-ID " + ticket.hallazgoId() + " · " + ticket.activo() + " · " + ticket.software() + " · Versión " + ticket.versionSoftware() + "\n" + ticket.vulnerabilidad());
        ComboBox<String> accion = formulario.elemento("accion");
        accion.getItems().setAll("Parche", "Actualización", "Configuración", "Control compensatorio", "Otro");
        TextArea detalle = formulario.elemento("detalle");
        TextArea metodo = formulario.elemento("metodo");
        TextArea resultado = formulario.elemento("resultado");
        TextArea riesgo = formulario.elemento("riesgo");
        TextArea evidencia = formulario.elemento("evidencia");
        TextField anterior = formulario.elemento("anterior");
        anterior.setText(ticket.versionSoftware());
        TextField posterior = formulario.elemento("posterior");
        DatePicker fecha = formulario.elemento("fecha");
        fecha.setValue(LocalDate.now());
        java.util.List<Path> archivos = new java.util.ArrayList<>();
        Label nombre = formulario.elemento("nombre");
        String sinAdjuntos = nombre.getText();
        Button adjuntar = formulario.elemento("adjuntar");
        Button quitar = formulario.elemento("quitar");
        adjuntar.setOnAction(e -> {
            FileChooser selector = new FileChooser();
            selector.getExtensionFilters().add(new FileChooser.ExtensionFilter("Evidencias", "*.png", "*.jpg", "*.jpeg", "*.pdf", "*.txt", "*.log"));
            var elegidos = selector.showOpenMultipleDialog(owner);
            if (elegidos == null || elegidos.isEmpty()) return;
            archivos.clear();
            archivos.addAll(elegidos.stream().map(java.io.File::toPath).toList());
            nombre.setText(archivos.stream().map(p -> p.getFileName().toString()).collect(java.util.stream.Collectors.joining(", ")));
            quitar.setDisable(false);
        });
        quitar.setOnAction(e -> {
            archivos.clear();
            nombre.setText(sinAdjuntos);
            quitar.setDisable(true);
        });
        Label error = formulario.elemento("error");
        javafx.geometry.Rectangle2D pantalla = Screen.getScreensForRectangle(owner.getX(), owner.getY(), owner.getWidth(), owner.getHeight()).getFirst().getVisualBounds();
        ScrollPane scroll = formulario.raiz();
        scroll.setPrefViewportHeight(Math.min(760, pantalla.getHeight() * 0.85 - 90));
        scroll.setPrefViewportWidth(Math.min(1050, pantalla.getWidth() * 0.9 - 40));
        d.getDialogPane().setContent(scroll);
        d.getDialogPane().getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
        Ui.tema(d.getDialogPane(), owner);
        Ui.protegerEscritura(d);
        d.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            e.consume();
            String ac = accion.getValue(), de = detalle.getText(), an = anterior.getText(), po = posterior.getText(), me = metodo.getText(), re = resultado.getText(), ri = riesgo.getText(), ev = evidencia.getText();
            LocalDate fe = fecha.getValue();
            var seleccion = java.util.List.copyOf(archivos);
            g.setDisable(true);
            d.getDialogPane().lookupButton(ButtonType.OK).setDisable(true);
            Ui.tarea(() -> {
                var adjuntos = new java.util.ArrayList<InformeMitigacion.Adjunto>();
                try {
                    for (Path path : seleccion) {
                        try (var archivo = Files.newInputStream(path)) {
                            byte[] bytes = archivo.readNBytes(5242881);
                            if (bytes.length > 5242880)
                                throw new IllegalArgumentException(path.getFileName() + " supera 5 MB.");
                            adjuntos.add(new InformeMitigacion.Adjunto(path.getFileName().toString(), bytes));
                        }
                    }
                } catch (java.io.IOException ex) {
                    throw new IllegalArgumentException("No se pudo leer la evidencia.", ex);
                }
                AppContext.getInstance().getTicketService().presentar(ticket.id(), new InformeMitigacion(ac, de, an, po, fe, me, re, ri, ev, adjuntos));
                return true;
            }, r -> {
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
