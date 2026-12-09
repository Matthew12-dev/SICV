package com.demo.VulnTrack;

import com.demo.VulnTrack.config.AppContext;

import javafx.fxml.FXMLLoader;
import javafx.scene.*;

import java.io.IOException;

public final class TicketsView {
    private TicketsView() {
    }

    public static Parent cargar() throws IOException {
        FXMLLoader l = new FXMLLoader(TicketsView.class.getResource("tickets-view.fxml"));
        l.setControllerFactory(AppContext.getInstance()::getController);
        Parent root = l.load();
        TicketsController controller = l.getController();
        root.getProperties().put("controller", controller);
        controller.configurar();
        return root;
    }

    public static void configurarNavegacion(Parent root, NavegacionVistas nav) {
        ((TicketsController) root.getProperties().get("controller")).configurarNavegacion(nav);
    }

    public static void mostrar(Scene scene) {
        mostrar(scene, null);
    }

    static void mostrar(Scene scene, Long ticketId) {
        try {
            Parent root = cargar();
            if (ticketId != null) ((TicketsController) root.getProperties().get("controller")).enfocar(ticketId);
            NavegacionVistas nav = NavegacionVistas.obtener(scene);
            configurarNavegacion(root, nav);
            nav.abrir(root, "VulnTrack · Tickets");
        } catch (IOException ex) {
            Ui.error(scene.getWindow(), ex);
        }
    }
}
