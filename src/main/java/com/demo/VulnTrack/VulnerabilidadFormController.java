package com.demo.VulnTrack;

import com.demo.VulnTrack.service.IVulnerabilidadService;


import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

public final class VulnerabilidadFormController {
    @FXML
    private DialogPane panel;
    @FXML
    private GridPane formulario;
    @FXML
    private Label contexto, error, consultaInfo, procedenciaInfo;
    @FXML
    private TextField cve, cwe, titulo, score;
    @FXML
    private TextArea vector, observaciones;
    @FXML
    private ComboBox<Severidad> severidad;
    @FXML
    private ComboBox<EstadoVulnerabilidad> estado;
    @FXML
    private ComboBox<EvaluacionCvss> evaluaciones;
    @FXML
    private DatePicker fecha;
    @FXML
    private ButtonType guardar, cancelar;
    private boolean guardando, rellenando;
    private CvssProcedencia procedencia;
    private CveClient cliente = codigo -> NvdCveClient.compartido().consultar(codigo);
    private Task<ResultadoCve> consulta;

    @FXML
    private void initialize() {
        Ui.colorearDialogo(panel);
        severidad.getItems().setAll(Severidad.values());
        estado.getItems().setAll(EstadoVulnerabilidad.values());
        estado.setValue(EstadoVulnerabilidad.NO_MITIGADO);
        fecha.setEditable(false);
        fecha.setValue(LocalDate.now());
        evaluaciones.setDisable(true);
        procedenciaInfo.managedProperty().bind(procedenciaInfo.visibleProperty());
        vector.managedProperty().bind(vector.visibleProperty());
        mostrarProcedencia();
        score.textProperty().addListener((o, a, n) -> manual());
        severidad.valueProperty().addListener((o, a, n) -> manual());
        cve.textProperty().addListener((o, a, n) -> {
            if (rellenando) return;
            boolean importado = procedencia != null;
            manual();
            evaluaciones.getItems().clear();
            evaluaciones.setDisable(true);
            consultaInfo.setText("");
            if (importado) {
                score.clear();
                severidad.setValue(null);
            }
        });
        evaluaciones.valueProperty().addListener((o, a, n) -> {
            if (n == null || rellenando) return;
            rellenando = true;
            score.setText(n.score().toPlainString());
            severidad.setValue(n.severidad());
            procedencia = n.procedencia();
            mostrarProcedencia();
            rellenando = false;
        });
    }

    public void configurarCliente(CveClient cliente) {
        this.cliente = java.util.Objects.requireNonNull(cliente);
    }

    public void configurar(Dialog<Vulnerabilidad> dialogo, IVulnerabilidadService service, long swId, Vulnerabilidad original) {
        if (original != null && original.swId() != swId)
            throw new IllegalArgumentException("El hallazgo no pertenece a este software.");
        contexto.setText("SW-ID: " + swId + (original == null ? " · V-ID automático" : " · V-ID: " + original.id()));
        panel.setHeaderText(original == null ? "Agregar vulnerabilidad" : "Editar vulnerabilidad");
        observaciones.setEditable(Seguridad.es(Rol.TECNICO));
        if (original != null) {
            rellenando = true;
            cve.setText(original.cve());
            cwe.setText(original.cwe());
            titulo.setText(original.titulo());
            severidad.setValue(original.severidad());
            score.setText(original.score() == null ? "" : original.score().toPlainString());
            estado.setValue(original.estado());
            fecha.setValue(original.fechaDeteccion());
            observaciones.setText(Objects.toString(original.observaciones(), ""));
            procedencia = original.procedencia();
            mostrarProcedencia();
            rellenando = false;
        }
        if (Sesion.actual() != null) {
            estado.setDisable(true);
            if (original == null) estado.setValue(EstadoVulnerabilidad.NO_MITIGADO);
        }
        dialogo.setOnCloseRequest(e -> {
            if (guardando) e.consume();
        });
        dialogo.setOnHidden(e -> {
            if (consulta != null && !consulta.isDone()) consulta.cancel(true);
        });
        panel.lookupButton(guardar).addEventFilter(ActionEvent.ACTION, e -> {
            e.consume();
            if (guardando || (consulta != null && !consulta.isDone())) return;
            String cv = cve.getText(), cw = cwe.getText(), ti = titulo.getText(), sc = score.getText();
            Severidad se = severidad.getValue();
            EstadoVulnerabilidad es = estado.getValue();
            LocalDate fe = fecha.getValue();
            CvssProcedencia origen = procedencia;
            String nota = observaciones.isEditable() ? observaciones.getText() : null;
            Task<Vulnerabilidad> tarea = new Task<>() {
                @Override
                protected Vulnerabilidad call() {
                    return service.guardar(swId, original == null ? 0 : original.id(), cv, cw, ti, se, sc, es, fe, origen, nota);
                }
            };
            ocupar(true);
            error.setText("Guardando…");
            tarea.setOnSucceeded(fin -> {
                ocupar(false);
                dialogo.setResult(tarea.getValue());
                dialogo.close();
            });
            tarea.setOnFailed(fin -> {
                ocupar(false);
                error.setText(tarea.getException().getMessage());
            });
            iniciar(tarea, "guardar-vulnerabilidad-sql");
        });
    }

    @FXML
    private void consultarCve() {
        if (guardando || (consulta != null && !consulta.isDone())) return;
        final String codigo;
        try {
            codigo = NvdCveClient.validarCve(cve.getText());
        } catch (IllegalArgumentException ex) {
            consultaInfo.setText(ex.getMessage());
            return;
        }
        cve.setText(codigo);
        formulario.setDisable(true);
        panel.lookupButton(guardar).setDisable(true);
        consultaInfo.setText("Consultando NVD…");
        Task<ResultadoCve> tarea = new Task<>() {
            @Override
            protected ResultadoCve call() throws Exception {
                return cliente.consultar(codigo);
            }
        };
        consulta = tarea;
        tarea.setOnSucceeded(e -> {
            terminarConsulta();
            if (!codigo.equals(cve.getText())) return;
            ResultadoCve resultado = tarea.getValue();
            evaluaciones.getItems().setAll(resultado.evaluaciones());
            evaluaciones.setDisable(resultado.evaluaciones().isEmpty());
            if (!resultado.encontrado())
                consultaInfo.setText("CVE no encontrado en NVD. Puedes registrar los datos manualmente.");
            else if (resultado.rechazado())
                consultaInfo.setText("NVD marca este CVE como rechazado. Revisa el identificador antes de registrar.");
            else {
                if (cwe.getText().isBlank() && !resultado.cwes().isEmpty()) cwe.setText(resultado.cwes().getFirst());
                if (resultado.evaluaciones().isEmpty())
                    consultaInfo.setText("Sin evaluación CVSS 4.0 disponible. No se utiliza CVSS 3.1 ni se asigna cero. Puedes guardar sin score.");
                else {
                    consultaInfo.setText(resultado.evaluaciones().size() == 1 ? "Evaluación CVSS 4.0 cargada. Revisa los datos antes de guardar." : "Hay varias evaluaciones CVSS 4.0. Selecciona la fuente que utilizarás.");
                    if (resultado.evaluaciones().size() == 1) evaluaciones.getSelectionModel().selectFirst();
                }
            }
        });
        tarea.setOnFailed(e -> {
            terminarConsulta();
            consultaInfo.setText(tarea.getException().getMessage());
        });
        tarea.setOnCancelled(e -> terminarConsulta());
        iniciar(tarea, "consulta-nvd");
    }

    private void terminarConsulta() {
        formulario.setDisable(false);
        panel.lookupButton(guardar).setDisable(false);
    }

    private void manual() {
        if (rellenando) return;
        procedencia = null;
        rellenando = true;
        evaluaciones.getSelectionModel().clearSelection();
        rellenando = false;
        mostrarProcedencia();
    }

    private void mostrarProcedencia() {
        boolean importada = procedencia != null;
        vector.setVisible(importada);
        procedenciaInfo.setVisible(importada);
        vector.setText(importada ? procedencia.vector() : "");
        procedenciaInfo.setText(importada ? "NVD · CVSS " + procedencia.version() + " · " + procedencia.fuente() + " · " + procedencia.tipo() + " · Consulta: " + DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("America/Lima")).format(procedencia.fechaConsulta()) : "");
    }

    private void ocupar(boolean valor) {
        guardando = valor;
        formulario.setDisable(valor);
        panel.lookupButton(guardar).setDisable(valor);
        panel.lookupButton(cancelar).setDisable(valor);
    }

    private void iniciar(Task<?> tarea, String nombre) {
        Thread hilo = new Thread(tarea, nombre);
        hilo.setDaemon(true);
        hilo.start();
    }
}
