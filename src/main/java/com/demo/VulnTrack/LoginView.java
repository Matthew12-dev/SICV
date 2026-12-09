package com.demo.VulnTrack;

import com.demo.VulnTrack.config.AppContext;

import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.stage.Stage;

import java.io.IOException;

public final class LoginView {
    private LoginView() {
    }

    private static Scene crearEscena(Stage stage, Parent root) {
        // Conserva el tamaño útil actual al cambiar de vista en una ventana maximizada.
        Scene anterior = stage.getScene();
        return anterior == null ? new Scene(root, 1050, 700) : new Scene(root, anterior.getWidth(), anterior.getHeight());
    }

    public static void mostrar(Stage stage) {
        try {
            FXMLLoader l = new FXMLLoader(LoginView.class.getResource("login-view.fxml"));
            l.setControllerFactory(AppContext.getInstance()::getController);
            Parent root = l.load();
            ((LoginController) l.getController()).configurar(stage);
            stage.setScene(crearEscena(stage, root));
            stage.setTitle("VulnTrack · Iniciar sesión");
            stage.show();
            stage.setMaximized(true);
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo cargar LoginView.", ex);
        }
    }

    public static void principal(Stage stage) {
        if (Sesion.exigir().cambiarClave()) {
            Ui.cambiarClave(stage, () -> principal(stage));
            if (Sesion.actual() != null && Sesion.actual().cambiarClave()) {
                AppContext.getInstance().getAutenticacionService().salir();
                mostrar(stage);
            }
            return;
        }
        try {
            Parent root;
            InventarioController controller = null;
            if (Sesion.exigir().rol() == Rol.ESPECIALISTA) root = TicketsView.cargar();
            else {
                FXMLLoader l = new FXMLLoader(LoginView.class.getResource("inventario-view.fxml"));
                l.setControllerFactory(AppContext.getInstance()::getController);
                root = l.load();
                controller = l.getController();
            }
            Scene sc = crearEscena(stage, root);
            stage.setScene(sc);
            NavegacionVistas nav = NavegacionVistas.obtener(sc);
            if (controller != null) {
                controller.configurarNavegacion(nav);
                controller.configurar(AppContext.getInstance().getInventarioService());
            } else TicketsView.configurarNavegacion(root, nav);
            sc.addEventFilter(javafx.scene.input.InputEvent.ANY, e -> {
                if (Sesion.expirada()) {
                    AppContext.getInstance().getAutenticacionService().salir();
                    mostrar(stage);
                    e.consume();
                } else Sesion.actividad();
            });
            stage.setTitle("VulnTrack");
            stage.setMinWidth(900);
            stage.setMinHeight(600);
            stage.setMaximized(true);
            stage.show();
        } catch (IOException ex) {
            Ui.error(stage, ex);
        }
    }
}
