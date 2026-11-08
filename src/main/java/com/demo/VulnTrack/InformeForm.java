package com.demo.VulnTrack;
import com.demo.VulnTrack.config.AppContext;

import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;
import java.time.LocalDate;
import java.nio.file.*;
public final class InformeForm {
 private InformeForm(){}
 public static void mostrar(Window owner,Ticket ticket,Runnable fin){
  Dialog<Void> d=new Dialog<>();d.initOwner(owner);d.setResizable(true);d.setTitle("Informe de mitigación · Ticket #"+ticket.id());GridPane g=Ui.formulario();
  ColumnConstraints etiquetas=new ColumnConstraints();etiquetas.setPercentWidth(28);
  ColumnConstraints campos=new ColumnConstraints();campos.setPercentWidth(72);campos.setHgrow(Priority.ALWAYS);campos.setFillWidth(true);
  g.getColumnConstraints().setAll(etiquetas,campos);
  Label contexto=new Label("V-ID "+ticket.hallazgoId()+" · "+ticket.activo()+" · "+ticket.software()+" · Versión "+ticket.versionSoftware()+"\n"+ticket.vulnerabilidad());contexto.setWrapText(true);contexto.setMinWidth(0);contexto.setMaxWidth(Double.MAX_VALUE);g.add(contexto,0,0,2,1);
  ComboBox<String> accion=new ComboBox<>();accion.getItems().setAll("Parche","Actualización","Configuración","Control compensatorio","Otro");
  TextArea detalle=area(),metodo=area(),resultado=area(),riesgo=area(),evidencia=area();TextField anterior=new TextField(ticket.versionSoftware()),posterior=new TextField();DatePicker fecha=new DatePicker(LocalDate.now());fecha.setEditable(false);
  Ui.campo(g,1,"Acción *",accion);Ui.campo(g,2,"Detalle de intervención *",detalle);Ui.campo(g,3,"Versión anterior (si aplica)",anterior);Ui.campo(g,4,"Versión posterior (si aplica)",posterior);Ui.campo(g,5,"Fecha de intervención *",fecha);
  Ui.campo(g,6,"Método de verificación *",metodo);Ui.campo(g,7,"Resultado de verificación *",resultado);Ui.campo(g,8,"Limitaciones y riesgo residual *",riesgo);Ui.campo(g,9,"Evidencia / referencia *",evidencia);
  java.util.concurrent.atomic.AtomicReference<Path> archivo=new java.util.concurrent.atomic.AtomicReference<>();Label nombre=new Label("Sin adjunto · máximo 5 MB");Button adjuntar=new Button("Adjuntar evidencia");adjuntar.setOnAction(e->{FileChooser fc=new FileChooser();fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Evidencias","*.png","*.jpg","*.jpeg","*.pdf","*.txt","*.log"));java.io.File f=fc.showOpenDialog(owner);if(f!=null){archivo.set(f.toPath());nombre.setText(f.getName());}});Ui.campo(g,10,"Archivo opcional",new VBox(8,adjuntar,nombre));Label error=new Label();error.setMaxWidth(500);error.setWrapText(true);g.add(error,0,11,2,1);
  nombre.setWrapText(true);nombre.setMinWidth(0);error.setMaxWidth(Double.MAX_VALUE);accion.setMaxWidth(Double.MAX_VALUE);
  for(javafx.scene.Node nodo:g.getChildren()){
   if(nodo instanceof Label etiqueta){etiqueta.setWrapText(true);etiqueta.setMinWidth(0);}
   if(nodo instanceof javafx.scene.layout.Region region)region.setMinWidth(0);
  }
  javafx.geometry.Rectangle2D pantalla=Screen.getScreensForRectangle(owner.getX(),owner.getY(),owner.getWidth(),owner.getHeight()).getFirst().getVisualBounds();
  ScrollPane scroll=new ScrollPane(g);scroll.setFitToWidth(true);scroll.setPrefViewportHeight(Math.min(760,pantalla.getHeight()*0.85-90));scroll.setPrefViewportWidth(Math.min(1050,pantalla.getWidth()*0.9-40));d.getDialogPane().setContent(scroll);d.getDialogPane().getButtonTypes().setAll(ButtonType.OK,ButtonType.CANCEL);Ui.tema(d.getDialogPane(),owner);Ui.protegerEscritura(d);
  d.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION,e->{e.consume();String ac=accion.getValue(),de=detalle.getText(),an=anterior.getText(),po=posterior.getText(),me=metodo.getText(),re=resultado.getText(),ri=riesgo.getText(),ev=evidencia.getText();LocalDate fe=fecha.getValue();Path path=archivo.get();g.setDisable(true);d.getDialogPane().lookupButton(ButtonType.OK).setDisable(true);
   Ui.tarea(()->{try{if(path!=null&&Files.size(path)>5242880)throw new IllegalArgumentException("El adjunto supera 5 MB.");byte[] bytes=path==null?null:Files.readAllBytes(path);AppContext.getInstance().getTicketService().presentar(ticket.id(),new InformeMitigacion(ac,de,an,po,fe,me,re,ri,ev,path==null?null:path.getFileName().toString(),bytes));return true;}catch(java.io.IOException ex){throw new IllegalArgumentException("No se pudo leer la evidencia.",ex);}},r->{Ui.finalizarEscritura(d);fin.run();},ex->{g.setDisable(false);d.getDialogPane().lookupButton(ButtonType.OK).setDisable(false);error.setText(ex.getMessage());});});d.showAndWait();
 }
 private static TextArea area(){TextArea t=new TextArea();t.setWrapText(true);t.setPrefRowCount(4);t.setPrefColumnCount(50);return t;}
}
