package com.demo.VulnTrack;
import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.repository.IVulnerabilidadRepository;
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
 public VulnerabilidadesController(IVulnerabilidadService service){this.service=java.util.Objects.requireNonNull(service);}

 @FXML private BorderPane raiz;
 @FXML private Label contexto,aviso;
 @FXML private TextField buscar;
 @FXML private Button atras,adelante,agregar,editar,eliminar,actualizar;
 @FXML private TableView<Vulnerabilidad> tabla;
 @FXML private TableColumn<Vulnerabilidad,String> columnaId,columnaCve,columnaCwe,columnaTitulo,
         columnaSeveridad,columnaScore,columnaEstado,columnaFecha;
 private final ObservableList<Vulnerabilidad> datos=FXCollections.observableArrayList();
 private final BooleanProperty ocupado=new SimpleBooleanProperty();
 private IVulnerabilidadRepository repository;
 private IVulnerabilidadService service;
 private long swId;
 @FXML private void initialize() {
  boolean tecnico = Seguridad.es(Rol.TECNICO);
  boolean puedeEditar = Seguridad.es(Rol.TECNICO, Rol.ESPECIALISTA);
  agregar.setVisible(tecnico);
  agregar.setManaged(tecnico);
  eliminar.setVisible(tecnico);
  eliminar.setManaged(tecnico);
  editar.setVisible(puedeEditar);
  editar.setManaged(puedeEditar);

  BooleanProperty sinGestion = new SimpleBooleanProperty(!tecnico);
  BooleanProperty sinEdicion = new SimpleBooleanProperty(!puedeEditar);
  var sinSeleccion = tabla.getSelectionModel().selectedItemProperty().isNull();
  actualizar.disableProperty().bind(ocupado);
  agregar.disableProperty().bind(ocupado.or(sinGestion));
  editar.disableProperty().bind(ocupado.or(sinEdicion).or(sinSeleccion));
  eliminar.disableProperty().bind(ocupado.or(sinGestion).or(sinSeleccion));
  tabla.disableProperty().bind(ocupado);
  columna(columnaId,v->Long.toString(v.id()));columna(columnaCve,Vulnerabilidad::cve);columna(columnaCwe,Vulnerabilidad::cwe);
  columna(columnaTitulo,Vulnerabilidad::titulo);columna(columnaSeveridad,v->v.severidad()==null?"Sin evaluar":v.severidad().toString());
  columna(columnaScore,v->v.score()==null?"Sin evaluación 4.0":v.score().toPlainString());columna(columnaEstado,v->v.estado().toString());
  columna(columnaFecha,v->v.fechaDeteccion().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
  ColumnasUniformes.configurar(tabla);
  FilteredList<Vulnerabilidad> filtrados=new FilteredList<>(datos);
  buscar.textProperty().addListener((o,a,n)->{String f=n.strip().toLowerCase(Locale.ROOT);
   filtrados.setPredicate(v->(v.id()+" "+v.cve()+" "+v.cwe()+" "+v.titulo()+" "+v.severidad()+" "+v.score()+" "+v.estado()+" "+v.fechaDeteccion()).toLowerCase(Locale.ROOT).contains(f));});
  SortedList<Vulnerabilidad> ordenados=new SortedList<>(filtrados);ordenados.comparatorProperty().bind(tabla.comparatorProperty());tabla.setItems(ordenados);
 }
 public void configurarNavegacion(NavegacionVistas nav){nav.configurarBotones(atras,adelante);raiz.getProperties().put("alMostrar",(Runnable)this::actualizar);}
 public void configurar(Software software,IVulnerabilidadRepository repository) {
  this.repository=Objects.requireNonNull(repository);service=AppContext.getInstance().getVulnerabilidadService(repository);swId=software.swId();
  contexto.setText("Activo #"+software.activoId()+" · SW-ID: "+swId+" · "+software.nombre()+" · Versión "+software.version());actualizar();
 }
 @FXML private void actualizar(){
  if(repository==null||ocupado.get())return;
  ejecutar(()->repository.listar(swId),lista->{datos.setAll(lista);cantidad();},"Consultando vulnerabilidades…");
 }
 @FXML private void agregar(){new VulnerabilidadForm(raiz.getScene().getWindow(),service,swId,null).showAndWait().ifPresent(this::guardado);}
 @FXML private void editar(){Vulnerabilidad v=tabla.getSelectionModel().getSelectedItem();if(v!=null)new VulnerabilidadForm(raiz.getScene().getWindow(),service,swId,v).showAndWait().ifPresent(this::guardado);}
 private void guardado(Vulnerabilidad v){
  datos.removeIf(a->a.id()==v.id());datos.add(v);buscar.clear();tabla.getSelectionModel().select(v);tabla.scrollTo(v);cantidad();
 }
 @FXML private void eliminar(){
  Vulnerabilidad v=tabla.getSelectionModel().getSelectedItem();if(v==null)return;
  Alert alerta=new Alert(Alert.AlertType.CONFIRMATION,"¿Eliminar V-ID "+v.id()+" · "+v.titulo()+" de este software?",ButtonType.OK,ButtonType.CANCEL);
  alerta.initOwner(raiz.getScene().getWindow());alerta.setTitle("Eliminar vulnerabilidad");
  alerta.setHeaderText("Se eliminará el hallazgo de esta instalación.");
  Ui.temaEliminacion(alerta.getDialogPane(),raiz.getScene().getWindow());
  if(alerta.showAndWait().orElse(ButtonType.CANCEL)==ButtonType.OK)eliminarConfirmado(v);
 }
 void eliminarConfirmado(Vulnerabilidad v){if(!ocupado.get())ejecutar(()->{service.eliminar(swId,v.id());return v;},r->{datos.removeIf(a->a.id()==r.id());cantidad();},"Eliminando vulnerabilidad…");}
 private <T> void ejecutar(Supplier<T> accion,Consumer<T> fin,String mensaje){
  ocupado.set(true);aviso.setText(mensaje);
  Task<T> tarea=new Task<>(){protected T call(){return accion.get();}};
  tarea.setOnSucceeded(e->{ocupado.set(false);fin.accept(tarea.getValue());});
  tarea.setOnFailed(e->{ocupado.set(false);aviso.setText(tarea.getException().getMessage());});
  Thread hilo=new Thread(tarea,"vulnerabilidades-sql");hilo.setDaemon(true);hilo.start();
 }
 private void cantidad(){aviso.setText(datos.isEmpty()?"Este software no tiene vulnerabilidades registradas.":datos.size()+" vulnerabilidades registradas");}
 private void columna(TableColumn<Vulnerabilidad,String> c,Function<Vulnerabilidad,String> f){c.setCellValueFactory(v->new ReadOnlyStringWrapper(f.apply(v.getValue())));}
}
