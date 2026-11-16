package com.demo.VulnTrack;
import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.service.ICuentaService;

import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.*;
import java.util.function.Function;
public final class CuentasView {
 private record Fila(Cuenta cuenta,boolean activa){}
 private CuentasView(){}
 public static void mostrar(Scene scene){
  if(!Sesion.exigir().administraCuentas())throw new SecurityException("No tienes permiso de gestión de cuentas.");
  ICuentaService service=AppContext.getInstance().getCuentaService();BorderPane root=new BorderPane();root.setPadding(new javafx.geometry.Insets(24));root.getStylesheets().add(CuentasView.class.getResource("tema.css").toExternalForm());
  TableView<Fila> tabla=new TableView<>();col(tabla,"Usuario",f->f.cuenta().usuario());col(tabla,"Nombre",f->f.cuenta().nombre());col(tabla,"Rol",f->f.cuenta().rol().name());col(tabla,"Activa",f->""+f.activa());col(tabla,"Gestiona cuentas",f->""+f.cuenta().administraCuentas());Label aviso=new Label();
  ColumnasUniformes.configurar(tabla);
  Runnable cargar=()->Ui.tarea(()->service.listar().stream().map(c->new Fila(c,service.activa(c.id()))).toList(),l->{tabla.getItems().setAll(l);aviso.setText(l.size()+" cuentas");},ex->aviso.setText(ex.getMessage()));
  Button atras=new Button("←"),adelante=new Button("→"),nuevo=new Button("Nueva cuenta"),editar=new Button("Editar / restablecer contraseña"),actualizar=new Button("Actualizar");
  Ui.colorBoton(nuevo,"boton-verde");Ui.colorBoton(editar,"boton-azul");Ui.colorBoton(actualizar,"boton-azul");
  nuevo.setOnAction(e->formulario(scene,service,null,cargar));editar.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());editar.setOnAction(e->formulario(scene,service,tabla.getSelectionModel().getSelectedItem(),cargar));actualizar.setOnAction(e->cargar.run());
  VBox top=new VBox(12);try{top.getChildren().add(FXMLLoader.load(CuentasView.class.getResource("session-bar.fxml")));}catch(java.io.IOException ex){Ui.error(scene.getWindow(),ex);}top.getChildren().addAll(new HBox(8,atras,adelante),new Label("Gestión de cuentas"),new HBox(12,nuevo,editar,actualizar),aviso,new Region());root.setTop(top);root.setCenter(tabla);NavegacionVistas nav=NavegacionVistas.obtener(scene);nav.configurarBotones(atras,adelante);nav.abrir(root,"VulnTrack · Cuentas");cargar.run();
 }
 private static void formulario(Scene scene,ICuentaService service,Fila fila,Runnable fin){
  Dialog<Void>d=new Dialog<>();d.initOwner(scene.getWindow());d.setTitle(fila==null?"Crear cuenta":"Editar cuenta / restablecer acceso");GridPane g=Ui.formulario();
  TextField usuario=new TextField(),nombre=new TextField(),correo=new TextField(),especialidad=new TextField();ComboBox<Rol> rol=new ComboBox<>();rol.getItems().setAll(Rol.values());CheckBox activa=new CheckBox("Activa"),gestion=new CheckBox("Permiso separado: gestionar cuentas");activa.setSelected(true);PasswordField nueva=new PasswordField(),admin=new PasswordField();nueva.setPromptText(fila==null?"Contraseña temporal (12–128 caracteres)":"Vacío: conservar; nueva: exigir cambio al iniciar");Label error=new Label();error.setMaxWidth(500);error.setWrapText(true);
  if(fila!=null){Cuenta c=fila.cuenta();usuario.setText(c.usuario());nombre.setText(c.nombre());correo.setText(c.correo());especialidad.setText(c.especialidad());rol.setValue(c.rol());activa.setSelected(fila.activa());gestion.setSelected(c.administraCuentas());}else rol.setValue(Rol.USUARIO);
  Ui.campo(g,0,"Usuario",usuario);Ui.campo(g,1,"Nombre",nombre);Ui.campo(g,2,"Correo",correo);Ui.campo(g,3,"Rol",rol);Ui.campo(g,4,"Especialidad",especialidad);g.add(activa,0,7);g.add(gestion,1,7);Ui.campo(g,8,"Contraseña temporal / restablecimiento",nueva);Ui.campo(g,9,"Tu contraseña (reautenticación)",admin);g.add(error,0,10,2,1);
  d.getDialogPane().setContent(g);d.getDialogPane().getButtonTypes().setAll(ButtonType.OK,ButtonType.CANCEL);Ui.tema(d.getDialogPane(),scene.getWindow());Ui.protegerEscritura(d);
  d.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION,e->{e.consume();String u=usuario.getText(),n=nombre.getText(),c=correo.getText(),es=especialidad.getText(),ar=null;Rol r=rol.getValue();boolean ac=activa.isSelected(),ge=gestion.isSelected();char[] np=nueva.getText().toCharArray(),ap=admin.getText().toCharArray();admin.clear();nueva.clear();g.setDisable(true);d.getDialogPane().lookupButton(ButtonType.OK).setDisable(true);
   Ui.tarea(()->{service.guardar(fila==null?0:fila.cuenta().id(),u,n,c,r,ac,ge,es,ar,np,ap);return true;},res->{Ui.finalizarEscritura(d);fin.run();},ex->{g.setDisable(false);d.getDialogPane().lookupButton(ButtonType.OK).setDisable(false);error.setText(ex.getMessage());});});d.showAndWait();
 }
 private static void col(TableView<Fila> t,String nombre,Function<Fila,String> dato){TableColumn<Fila,String> c=new TableColumn<>(nombre);c.setCellValueFactory(v->new javafx.beans.property.ReadOnlyStringWrapper(dato.apply(v.getValue())));t.getColumns().add(c);}
}
