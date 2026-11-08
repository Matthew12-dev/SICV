package com.demo.VulnTrack;
import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.service.ITicketService;

import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;
import java.time.LocalDate;
import java.util.*;
public final class TicketDialog {
 private record Opcion(Cuenta cuenta,int carga){public String toString(){return cuenta+" · "+carga+" tickets activos";}}
 private TicketDialog(){}
 public static void crear(Window owner,long hallazgo,Runnable fin){
  ITicketService service=AppContext.getInstance().getTicketService();
  Ui.tarea(()->service.especialistas(hallazgo).stream().map(c->new Opcion(c,service.carga(c.id()))).toList(),opciones->{
   if(opciones.isEmpty()){Ui.error(owner,new IllegalArgumentException("No hay especialistas activos. El gestor debe crear o activar una cuenta de Especialista."));return;}
   Dialog<Void> d=new Dialog<>();d.initOwner(owner);d.setTitle("Solicitar mitigación · V-ID "+hallazgo);GridPane g=Ui.formulario();
   ComboBox<Opcion> especialista=new ComboBox<>();especialista.getItems().setAll(opciones);especialista.setMaxWidth(520);especialista.setPromptText("Selecciona especialista");
   ComboBox<String> prioridad=new ComboBox<>();prioridad.getItems().setAll("BAJA","MEDIA","ALTA","URGENTE");prioridad.setValue("MEDIA");
   DatePicker objetivo=new DatePicker(LocalDate.now().plusDays(7));objetivo.setEditable(false);TextArea descripcion=new TextArea();descripcion.setPromptText("Describe la solicitud y la evidencia inicial");descripcion.setPrefRowCount(5);Label error=new Label();error.setWrapText(true);error.setMaxWidth(500);
   Ui.campo(g,0,"Especialista / especialidad / carga",especialista);Ui.campo(g,1,"Prioridad",prioridad);Ui.campo(g,2,"Fecha objetivo",objetivo);Ui.campo(g,3,"Descripción y evidencia",descripcion);g.add(error,0,4,2,1);
   d.getDialogPane().setContent(g);d.getDialogPane().getButtonTypes().setAll(ButtonType.OK,ButtonType.CANCEL);Ui.tema(d.getDialogPane(),owner);Ui.protegerEscritura(d);
   d.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION,e->{e.consume();if(especialista.getValue()==null){error.setText("Selecciona especialista.");return;}long id=especialista.getValue().cuenta().id();String texto=descripcion.getText(),pri=prioridad.getValue();LocalDate fecha=objetivo.getValue();g.setDisable(true);d.getDialogPane().lookupButton(ButtonType.OK).setDisable(true);
    Ui.tarea(()->service.crear(hallazgo,id,texto,pri,fecha),r->{Ui.finalizarEscritura(d);fin.run();},ex->{g.setDisable(false);d.getDialogPane().lookupButton(ButtonType.OK).setDisable(false);error.setText(ex.getMessage());});});d.showAndWait();
  },ex->Ui.error(owner,ex));
 }
 public static void reasignar(Window owner,Ticket ticket,Runnable fin){ITicketService service=AppContext.getInstance().getTicketService();Ui.tarea(()->service.especialistas(ticket.hallazgoId()),lista->{ChoiceDialog<Cuenta> d=new ChoiceDialog<>(null,lista);d.initOwner(owner);d.setTitle("Reasignar ticket");d.setHeaderText("Selecciona el nuevo especialista");Ui.tema(d.getDialogPane(),owner);d.showAndWait().ifPresent(c->{String comentario=Ui.comentario(owner,"Motivo de reasignación");if(comentario!=null)Ui.tarea(()->{service.transicion(ticket.id(),"REASIGNAR",comentario,c.id());return true;},r->fin.run(),ex->Ui.error(owner,ex));});},ex->Ui.error(owner,ex));}
}
