package com.demo.VulnTrack;
import com.demo.VulnTrack.config.AppContext;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
public final class SessionBarController {
 @FXML private HBox barra;
 @FXML private Label cuenta;
 @FXML private Button cuentas;
 @FXML private void initialize(){Cuenta c=Sesion.actual();barra.setVisible(c!=null);barra.setManaged(c!=null);if(c!=null){cuenta.setText(c.nombre()+" · "+c.rol());cuentas.setVisible(c.administraCuentas());cuentas.setManaged(c.administraCuentas());}}
 @FXML private void tickets(){TicketsView.mostrar(barra.getScene());}
 @FXML private void cuentas(){CuentasView.mostrar(barra.getScene());}
 @FXML private void cambiarClave(){Ui.cambiarClave(barra.getScene().getWindow(),()->cuenta.setText(Sesion.exigir().nombre()+" · "+Sesion.exigir().rol()));}
 @FXML private void salir(){AppContext.getInstance().getAutenticacionService().salir();LoginView.mostrar((Stage)barra.getScene().getWindow());}
}
