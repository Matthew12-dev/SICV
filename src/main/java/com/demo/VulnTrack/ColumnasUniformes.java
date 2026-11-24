package com.demo.VulnTrack;

import javafx.scene.control.ConstrainedColumnResizeBase;
import javafx.scene.control.TableView;
import javafx.util.Callback;

/** Reparte el ancho útil de cada tabla entre sus columnas visibles. */
public final class ColumnasUniformes {
    private ColumnasUniformes() {}

    public static <S> void configurar(TableView<S> tabla) {
        for (var columna : tabla.getColumns()) {
            columna.setMinWidth(0);
            columna.setMaxWidth(Double.MAX_VALUE);
            columna.setResizable(false);
        }
        tabla.setColumnResizePolicy(new Politica());
    }

    @SuppressWarnings({"rawtypes", "unchecked"}) // La API de TableView declara el callback sin tipo de fila.
    private static final class Politica extends ConstrainedColumnResizeBase
            implements Callback<TableView.ResizeFeatures, Boolean> {
        @Override
        public Boolean call(TableView.ResizeFeatures cambio) {
            return distribuir(cambio);
        }

        private <S> boolean distribuir(TableView.ResizeFeatures<S> cambio) {
            var columnas = cambio.getTable().getVisibleLeafColumns();
            double disponible = cambio.getContentWidth();
            if (columnas.isEmpty() || disponible <= 0) return false;

            // Los límites acumulados evitan huecos por redondeo a píxeles.
            double usado = 0;
            for (int i = 0; i < columnas.size(); i++) {
                double limite = disponible * (i + 1) / columnas.size();
                cambio.setColumnWidth(columnas.get(i), limite - usado);
                usado += columnas.get(i).getWidth();
            }
            return true;
        }
    }
}
