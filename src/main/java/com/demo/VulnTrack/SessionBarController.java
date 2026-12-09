package com.demo.VulnTrack;

import com.demo.VulnTrack.config.AppContext;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;

public final class SessionBarController {
    @FXML
    private HBox barra;
    @FXML
    private Button cuentas, auditoria, areas, inventario;

    @FXML
    private void initialize() {
        Cuenta c = Sesion.actual();
        barra.setVisible(c != null);
        barra.setManaged(c != null);
        if (c != null) {
            visibilidad(cuentas, c.administraCuentas());
            visibilidad(auditoria, c.administraCuentas() || c.rol() == Rol.ESPECIALISTA);
            visibilidad(areas, c.rol() != Rol.ESPECIALISTA);
            visibilidad(inventario, c.rol() != Rol.ESPECIALISTA);
        }
    }

    private void visibilidad(Button boton, boolean visible) {
        boton.setVisible(visible);
        boton.setManaged(visible);
    }

    @FXML
    private void tickets() {
        TicketsView.mostrar(barra.getScene());
    }

    @FXML
    private void inventario() {
        NavegacionVistas.obtener(barra.getScene()).irAlInicio();
    }

    @FXML
    private void activos() {
        CatalogoView.mostrar(barra.getScene(), false);
    }

    @FXML
    private void servicios() {
        CatalogoView.mostrar(barra.getScene(), true);
    }

    @FXML
    private void areas() {
        AreasView.mostrar(barra.getScene());
    }

    @FXML
    private void auditoria() {
        AuditoriaView.mostrar(barra.getScene());
    }

    @FXML
    private void cuentas() {
        CuentasView.mostrar(barra.getScene());
    }

    @FXML
    private void cambiarClave() {
        Ui.cambiarClave(barra.getScene().getWindow(), () -> {
        });
    }

    @FXML
    private void salir() {
        AppContext.getInstance().getAutenticacionService().salir();
        LoginView.mostrar((Stage) barra.getScene().getWindow());
    }
}
