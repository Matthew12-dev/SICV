package com.demo.VulnTrack;
import com.demo.VulnTrack.service.ITicketService;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import java.util.*;
import java.util.function.*;
public final class TicketsController {
 public TicketsController(ITicketService service){this.service=java.util.Objects.requireNonNull(service);}

 @FXML private BorderPane raiz;
 @FXML private Button atras,adelante;
 @FXML private FlowPane acciones;
 @FXML private TableView<Ticket> tabla;
 @FXML private TextField buscar;
 @FXML private Label aviso;
 private final ITicketService service;
 private final Map<String,Button> botones=new LinkedHashMap<>();
 private boolean ocupado;
 @FXML private void initialize(){
  col("Ticket",t->""+t.id());col("V-ID",t->""+t.hallazgoId());col("Activo",Ticket::activo);col("Software",Ticket::software);col("Vulnerabilidad",Ticket::vulnerabilidad);col("Técnico",Ticket::tecnico);col("Especialista",Ticket::especialista);col("Estado",Ticket::estado);col("Prioridad",Ticket::prioridad);col("Fecha objetivo",t->t.fechaObjetivo().toString());
  for(String accion:new String[]{"ACEPTAR","RECHAZAR","REASIGNAR","CANCELAR","INFORME","VALIDAR","DEVOLVER","REABRIR","DETALLE","ADJUNTOS","SOFTWARE"}){Button b=new Button(accion.replace('_',' '));
   Ui.colorBoton(b,switch(accion){
    case "ACEPTAR","INFORME","VALIDAR" -> "boton-verde";
    case "RECHAZAR","CANCELAR","DEVOLVER" -> "boton-rojo";
    default -> "boton-azul";
   });b.setOnAction(e->accion(accion));botones.put(accion,b);acciones.getChildren().add(b);}
  tabla.getSelectionModel().selectedItemProperty().addListener((o,a,n)->permisos());buscar.textProperty().addListener((o,a,n)->filtrar());
 }
 private List<Ticket> datos=List.of();
 public void configurar(){actualizar();}
 public void configurarNavegacion(NavegacionVistas nav){nav.configurarBotones(atras,adelante);}
 @FXML private void actualizar(){ejecutar(service::listar,lista->{datos=lista;filtrar();aviso.setText(lista.size()+" tickets visibles");});}
 private void filtrar(){String f=buscar.getText()==null?"":buscar.getText().toLowerCase(Locale.ROOT);tabla.getItems().setAll(datos.stream().filter(t->(t+" "+t.activo()+" "+t.software()+" "+t.tecnico()+" "+t.especialista()).toLowerCase(Locale.ROOT).contains(f)).toList());}
 private void permisos(){Ticket t=tabla.getSelectionModel().getSelectedItem();Rol rol=Sesion.actual()==null?Rol.USUARIO:Sesion.actual().rol();for(var e:botones.entrySet()){
  String a=e.getKey();boolean permitido=t!=null;
  if(Set.of("ACEPTAR","RECHAZAR").contains(a))permitido&=rol==Rol.ESPECIALISTA&&t!=null&&t.estado().equals("PENDIENTE");
  if(a.equals("INFORME"))permitido&=rol==Rol.ESPECIALISTA&&t!=null&&t.estado().equals("EN_ATENCION");
  if(Set.of("VALIDAR","DEVOLVER").contains(a))permitido&=rol==Rol.TECNICO&&t!=null&&t.estado().equals("PENDIENTE_VALIDACION");
  if(a.equals("REABRIR"))permitido&=rol==Rol.TECNICO&&t!=null&&t.estado().equals("CERRADO");
  if(Set.of("REASIGNAR","CANCELAR").contains(a))permitido&=rol==Rol.TECNICO&&t!=null&&Set.of("PENDIENTE","EN_ATENCION","RECHAZADO").contains(t.estado());
  e.getValue().setDisable(!permitido||ocupado);
 }}
 private void accion(String accion){Ticket t=tabla.getSelectionModel().getSelectedItem();if(t==null||ocupado)return;
  if(accion.equals("INFORME")){InformeForm.mostrar(raiz.getScene().getWindow(),t,this::actualizar);return;}
  if(accion.equals("REASIGNAR")){TicketDialog.reasignar(raiz.getScene().getWindow(),t,this::actualizar);return;}
  if(accion.equals("DETALLE")){ejecutar(()->service.detalle(t.id()),texto->{Dialog<Void>d=new Dialog<>();d.initOwner(raiz.getScene().getWindow());d.setTitle(t.toString());TextArea area=new TextArea("Solicitud: "+t.descripcion()+"\n\n"+texto);area.setEditable(false);area.setWrapText(true);area.setPrefSize(750,550);d.getDialogPane().setContent(area);d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);Ui.tema(d.getDialogPane(),raiz.getScene().getWindow());d.showAndWait();});return;}
  if(accion.equals("SOFTWARE")){ejecutar(()->service.software(t.id()),sw->VulnerabilidadesView.mostrar(raiz.getScene().getWindow(),sw));return;}
  if(accion.equals("ADJUNTOS")){ejecutar(()->service.adjuntos(t.id()),adjuntos->{if(adjuntos.isEmpty()){aviso.setText("El ticket no tiene archivos adjuntos.");return;}ChoiceDialog<Long>d=new ChoiceDialog<>(adjuntos.keySet().iterator().next(),adjuntos.keySet());d.initOwner(raiz.getScene().getWindow());d.setHeaderText(adjuntos.toString());Ui.tema(d.getDialogPane(),raiz.getScene().getWindow());Ui.colorBoton(d.getDialogPane().lookupButton(ButtonType.OK),"boton-azul");d.showAndWait().ifPresent(id->{FileChooser fc=new FileChooser();fc.setInitialFileName(adjuntos.get(id));java.io.File f=fc.showSaveDialog(raiz.getScene().getWindow());if(f!=null)ejecutar(()->{try{java.nio.file.Files.write(f.toPath(),service.descargar(t.id(),id));return true;}catch(java.io.IOException ex){throw new IllegalArgumentException("No se pudo guardar el archivo.",ex);}},r->aviso.setText("Evidencia guardada."));});});return;}
  String comentario=Ui.comentario(raiz.getScene().getWindow(),accion+" · Ticket #"+t.id());if(comentario!=null)ejecutar(()->{service.transicion(t.id(),accion,comentario,null);return true;},r->actualizar());
 }
 private <T> void ejecutar(Supplier<T> accion,Consumer<T> fin){if(ocupado)return;ocupado=true;tabla.setDisable(true);permisos();aviso.setText("Procesando…");Ui.tarea(accion,r->{ocupado=false;tabla.setDisable(false);fin.accept(r);permisos();},ex->{ocupado=false;tabla.setDisable(false);aviso.setText(ex.getMessage());permisos();});}
 private void col(String titulo,Function<Ticket,String> dato){TableColumn<Ticket,String> c=new TableColumn<>(titulo);c.setPrefWidth(titulo.equals("Vulnerabilidad")?240:145);c.setCellValueFactory(v->new javafx.beans.property.ReadOnlyStringWrapper(dato.apply(v.getValue())));tabla.getColumns().add(c);}
}
