package com.demo.VulnTrack;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.TableColumn;

import java.io.IOException;
import java.util.Objects;
import java.util.function.Function;

record VistaFxml<T extends Parent>(T raiz, FXMLLoader cargador) {
    static <T extends Parent> VistaFxml<T> cargar(String archivo) {
        FXMLLoader cargador = new FXMLLoader(Objects.requireNonNull(VistaFxml.class.getResource(archivo), archivo));
        try {
            return new VistaFxml<>(cargador.load(), cargador);
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo cargar " + archivo, ex);
        }
    }

    @SuppressWarnings("unchecked") // El tipo del control lo declara el FXML.
    <N> N elemento(String id) {
        return (N) Objects.requireNonNull(cargador.getNamespace().get(id), "Falta fx:id=" + id);
    }

    void abrir(Scene escena, String titulo, Runnable alMostrar) {
        NavegacionVistas navegacion = NavegacionVistas.obtener(escena);
        navegacion.configurarBotones(elemento("atras"), elemento("adelante"));
        if (alMostrar != null) raiz.getProperties().put("alMostrar", alMostrar);
        navegacion.abrir(raiz, titulo);
    }

    <F> void columna(String id, Function<F, ?> dato) {
        TableColumn<F, String> columna = elemento(id);
        columna(columna, dato);
    }

    static <F> void columna(TableColumn<F, String> columna, Function<F, ?> dato) {
        columna.setCellValueFactory(fila ->
                new ReadOnlyStringWrapper(Objects.toString(dato.apply(fila.getValue()), "")));
    }
}
