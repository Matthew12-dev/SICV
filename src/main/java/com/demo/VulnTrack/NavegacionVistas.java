package com.demo.VulnTrack;

import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;

/**
 * Historial de vistas de una sola ventana; conserva tablas, filtros y selección.
 */
public final class NavegacionVistas {
    private record Pagina(Parent raiz, String titulo) {
    }

    private final Scene scene;
    private final Parent inventario;
    private final List<Pagina> historial = new ArrayList<>();
    private final ReadOnlyBooleanWrapper puedeRetroceder = new ReadOnlyBooleanWrapper();
    private final ReadOnlyBooleanWrapper puedeAvanzar = new ReadOnlyBooleanWrapper();
    private int indice;

    private NavegacionVistas(Scene scene) {
        this.scene = scene;
        inventario = scene.getRoot();
        historial.add(new Pagina(inventario, Seguridad.es(Rol.ESPECIALISTA) ? "VulnTrack · Tickets" : "VulnTrack — Inventario de activos"));
        scene.addEventHandler(javafx.scene.input.KeyEvent.KEY_PRESSED, evento -> {
            if (evento.getCode() == javafx.scene.input.KeyCode.ESCAPE && indice != 0) {
                irAlInicio();
                evento.consume();
            }
        });
    }

    public static NavegacionVistas obtener(Scene scene) {
        return (NavegacionVistas) scene.getProperties().computeIfAbsent(NavegacionVistas.class, clave -> new NavegacionVistas(scene));
    }

    public void configurarBotones(Button atras, Button adelante) {
        atras.disableProperty().bind(puedeRetroceder.not());
        adelante.disableProperty().bind(puedeAvanzar.not());
        atras.setOnAction(e -> retroceder());
        adelante.setOnAction(e -> avanzar());
    }

    public void abrir(Parent raiz, String titulo) {
        historial.subList(indice + 1, historial.size()).clear();
        historial.add(new Pagina(raiz, titulo));
        indice++;
        mostrar();
    }

    public void irAlInicio() {
        if (indice != 0) {
            indice = 0;
            mostrar();
        }
    }

    public void retroceder() {
        if (indice > 0) {
            indice--;
            mostrar();
        }
    }

    public void avanzar() {
        if (indice + 1 < historial.size()) {
            indice++;
            mostrar();
        }
    }

    private void mostrar() {
        Pagina pagina = historial.get(indice);
        if (pagina.raiz() != inventario) {
            pagina.raiz().getStyleClass().remove("modo-oscuro");
            if (inventario.getStyleClass().contains("modo-oscuro")) pagina.raiz().getStyleClass().add("modo-oscuro");
        }
        scene.setRoot(pagina.raiz());
        if (pagina.raiz().getProperties().get("alMostrar") instanceof Runnable actualizar) actualizar.run();
        if (scene.getWindow() instanceof Stage ventana) ventana.setTitle(pagina.titulo());
        puedeRetroceder.set(indice > 0);
        puedeAvanzar.set(indice + 1 < historial.size());
    }
}
