package com.demo.VulnTrack;
import com.demo.VulnTrack.config.AppContext;

import javafx.concurrent.Task;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;
import java.util.function.*;
public final class Ui {
 private Ui(){}
 public static <T> void tarea(Supplier<T> accion,Consumer<T> fin,Consumer<Throwable> error){Task<T> t=new Task<>(){protected T call(){return accion.get();}};t.setOnSucceeded(e->fin.accept(t.getValue()));t.setOnFailed(e->error.accept(t.getException()));Thread h=new Thread(t,"vulntrack-operacion");h.setDaemon(true);h.start();}
 public static void error(Window owner,Throwable ex){Alert a=new Alert(Alert.AlertType.ERROR,ex.getMessage()==null?"No se pudo completar la operación.":ex.getMessage());if(owner!=null)a.initOwner(owner);tema(a.getDialogPane(),owner);colorBoton(a.getDialogPane().lookupButton(ButtonType.OK),"boton-azul");a.showAndWait();}
 public static void tema(DialogPane panel,Window owner){
  String css=Ui.class.getResource("tema.css").toExternalForm();
  if(!panel.getStylesheets().contains(css))panel.getStylesheets().add(css);
  if((owner==null||owner.getScene().getRoot().getStyleClass().contains("modo-oscuro"))&&!panel.getStyleClass().contains("modo-oscuro"))panel.getStyleClass().add("modo-oscuro");
  colorearDialogo(panel);
 }
 public static void colorBoton(javafx.scene.Node boton,String clase){
  if(boton==null)return;
  boton.getStyleClass().removeAll("boton-verde","boton-rojo","boton-azul");
  boton.getStyleClass().add(clase);
 }
 public static void colorearDialogo(DialogPane panel){
  for(ButtonType tipo:panel.getButtonTypes()){
   String clase=switch(tipo.getButtonData()){
    case OK_DONE,YES,FINISH,APPLY -> "boton-verde";
    case CANCEL_CLOSE,NO -> "boton-rojo";
    default -> "boton-azul";
   };
   // Cerrar un detalle o una alerta es una acción de navegación.
   if(tipo==ButtonType.CLOSE)clase="boton-azul";
   colorBoton(panel.lookupButton(tipo),clase);
  }
 }
 public static void temaEliminacion(DialogPane panel,Window owner){
  tema(panel,owner);
  colorBoton(panel.lookupButton(ButtonType.OK),"boton-rojo");
  colorBoton(panel.lookupButton(ButtonType.CANCEL),"boton-azul");
 }
 public static GridPane formulario(){GridPane g=new GridPane();g.setHgap(12);g.setVgap(10);g.setPadding(new javafx.geometry.Insets(20));return g;}
 public static void campo(GridPane g,int fila,String texto,javafx.scene.Node control){g.add(new Label(texto),0,fila);g.add(control,1,fila);}
 public static String comentario(Window owner,String titulo){TextInputDialog d=new TextInputDialog();d.initOwner(owner);d.setTitle(titulo);d.setHeaderText("Indica el motivo o resultado de la operación");tema(d.getDialogPane(),owner);if(titulo.startsWith("RECHAZAR")||titulo.startsWith("CANCELAR")||titulo.startsWith("DEVOLVER"))temaEliminacion(d.getDialogPane(),owner);return d.showAndWait().orElse(null);}
 public static void protegerEscritura(Dialog<?> d){
  javafx.scene.Node guardar=d.getDialogPane().lookupButton(ButtonType.OK),cancelar=d.getDialogPane().lookupButton(ButtonType.CANCEL);
  if(cancelar!=null)cancelar.disableProperty().bind(guardar.disableProperty());
  ProgressIndicator progreso=new ProgressIndicator();progreso.setMaxSize(22,22);
  HBox estado=new HBox(10,progreso,new Label("Guardando, espera un momento…"));
  estado.visibleProperty().bind(guardar.disableProperty());estado.managedProperty().bind(estado.visibleProperty());
  javafx.scene.Node cabecera=d.getDialogPane().getHeader();
  d.getDialogPane().setHeader(cabecera==null?estado:new VBox(8,cabecera,estado));
  d.setOnCloseRequest(e->{if(guardar.isDisabled())e.consume();});
 }
 public static void finalizarEscritura(Dialog<?> d){
  // Libera la protección antes de cerrar también en el caso de cierre programático.
  d.getDialogPane().lookupButton(ButtonType.OK).setDisable(false);
  d.close();
 }
 public static void cambiarClave(Window owner,Runnable fin){
  Dialog<Void> d=new Dialog<>();d.initOwner(owner);d.setTitle("Cambiar contraseña");GridPane g=formulario();PasswordField anterior=new PasswordField(),nueva=new PasswordField(),repetir=new PasswordField();Label error=new Label();error.setWrapText(true);error.setMaxWidth(400);
  campo(g,0,"Contraseña actual",anterior);campo(g,1,"Nueva (12–128 caracteres)",nueva);campo(g,2,"Repite la nueva",repetir);g.add(error,0,3,2,1);d.getDialogPane().setContent(g);d.getDialogPane().getButtonTypes().setAll(ButtonType.OK,ButtonType.CANCEL);tema(d.getDialogPane(),owner);protegerEscritura(d);
  d.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION,e->{e.consume();if(!nueva.getText().equals(repetir.getText())){error.setText("Las contraseñas no coinciden.");return;}char[] a=anterior.getText().toCharArray(),n=nueva.getText().toCharArray();g.setDisable(true);d.getDialogPane().lookupButton(ButtonType.OK).setDisable(true);
   tarea(()->{AppContext.getInstance().getAutenticacionService().cambiarClave(a,n);return true;},r->{Ui.finalizarEscritura(d);fin.run();},ex->{g.setDisable(false);d.getDialogPane().lookupButton(ButtonType.OK).setDisable(false);error.setText(ex.getMessage());});});d.showAndWait();
 }
}
