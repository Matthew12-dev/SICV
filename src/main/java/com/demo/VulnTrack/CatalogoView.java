package com.demo.VulnTrack;

import com.demo.VulnTrack.ActivoEmpresa.Categoria;
import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.service.CatalogoService;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;

import java.util.List;
import java.util.Locale;

public final class CatalogoView {
    private CatalogoView() {
    }

    public static void mostrar(Scene escena, boolean soloServicios) {
        Sesion.exigir();
        CatalogoService servicio = AppContext.getInstance().getCatalogoService();
        VistaFxml<BorderPane> vista = VistaFxml.cargar("catalogo-view.fxml");
        var filas = FXCollections.<ActivoEmpresa>observableArrayList();
        var filtradas = new FilteredList<>(filas);
        var ordenadas = new SortedList<>(filtradas);
        TableView<ActivoEmpresa> tabla = vista.elemento("tabla");
        tabla.setItems(ordenadas);
        ordenadas.comparatorProperty().bind(tabla.comparatorProperty());
        vista.columna("colNombre", ActivoEmpresa::nombre);
        vista.columna("colCategoria", ActivoEmpresa::categoria);
        vista.columna("colArea", ActivoEmpresa::area);
        vista.columna("colResponsable", ActivoEmpresa::responsable);
        vista.columna("colEstado", ActivoEmpresa::estado);
        vista.columna("colCriticidad", ActivoEmpresa::criticidad);
        TableColumn<ActivoEmpresa, String> columnaCategoria = vista.elemento("colCategoria");
        columnaCategoria.setVisible(!soloServicios);
        ColumnasUniformes.configurar(tabla);

        Label titulo = vista.elemento("titulo");
        Label aviso = vista.elemento("aviso");
        TextField buscar = vista.elemento("buscar");
        ComboBox<String> categoria = vista.elemento("categoria");
        Button crear = vista.elemento("crear");
        if (soloServicios) {
            titulo.setText("Servicios");
            buscar.setPromptText("Buscar servicios…");
            ((Label) tabla.getPlaceholder()).setText("No hay servicios que mostrar.");
            crear.setText("+ Nuevo servicio");
        }
        Ui.visibilidad(categoria, !soloServicios);
        categoria.getItems().add("Todas las categorías");
        for (Categoria valor : Categoria.values()) categoria.getItems().add(valor.toString());
        categoria.getSelectionModel().selectFirst();
        Runnable filtrar = () -> {
            String consulta = buscar.getText().strip().toLowerCase(Locale.ROOT);
            int indice = categoria.getSelectionModel().getSelectedIndex();
            filtradas.setPredicate(a -> (soloServicios || indice <= 0 || a.categoria().ordinal() + 1 == indice) && (a.nombre() + " " + a.categoria() + " " + a.area() + " " + a.responsable() + " " + a.estado() + " " + a.criticidad()).toLowerCase(Locale.ROOT).contains(consulta));
        };
        buscar.textProperty().addListener((obs, anterior, nuevo) -> filtrar.run());
        categoria.valueProperty().addListener((obs, anterior, nuevo) -> filtrar.run());

        Button actualizar = vista.elemento("actualizar");
        Button abrir = vista.elemento("abrir");
        abrir.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull().or(tabla.disabledProperty()));
        abrir.setOnAction(e -> FichaActivoView.mostrar(escena, servicio, tabla.getSelectionModel().getSelectedItem().id()));
        Ui.alHacerDobleClic(tabla, abrir::fire);
        Runnable recargar = () -> {
            if (actualizar.isDisabled()) return;
            ActivoEmpresa seleccion = tabla.getSelectionModel().getSelectedItem();
            actualizar.setDisable(true);
            tabla.setDisable(true);
            aviso.setText("Consultando el catálogo…");
            Ui.tarea(() -> servicio.listar(soloServicios ? Categoria.SERVICIO : null), datos -> {
                filas.setAll(datos);
                if (seleccion != null)
                    datos.stream().filter(a -> a.id() == seleccion.id()).findFirst().ifPresent(tabla.getSelectionModel()::select);
                aviso.setText(datos.size() + (soloServicios ? " servicios" : " activos"));
                actualizar.setDisable(false);
                tabla.setDisable(false);
            }, ex -> {
                aviso.setText(ex.getMessage());
                actualizar.setDisable(false);
                tabla.setDisable(false);
            });
        };
        boolean puedeCrear = Seguridad.es(Rol.TECNICO);
        Ui.visibilidad(crear, puedeCrear);
        if (puedeCrear) {
            crear.disableProperty().bind(actualizar.disableProperty());
            crear.setOnAction(e -> nuevo(escena, servicio, soloServicios, recargar));
        }
        actualizar.setOnAction(e -> recargar.run());
        vista.abrir(escena, "VulnTrack · " + titulo.getText(), recargar);
    }

    private static void nuevo(Scene escena, CatalogoService servicio, boolean soloServicios, Runnable recargar) {
        Categoria categoria = Categoria.SERVICIO;
        if (!soloServicios) {
            ChoiceDialog<Categoria> tipo = new ChoiceDialog<>(Categoria.HARDWARE, List.of(Categoria.values()));
            tipo.initOwner(escena.getWindow());
            tipo.setTitle("Nuevo activo");
            tipo.setHeaderText("Selecciona la categoría");
            Ui.tema(tipo.getDialogPane(), escena.getWindow());
            categoria = tipo.showAndWait().orElse(null);
        }
        if (categoria == null) return;
        if (categoria == Categoria.HARDWARE) {
            new AgregarActivo(escena.getWindow(), AppContext.getInstance().getInventarioService()).showAndWait().ifPresent(equipo -> recargar.run());
            return;
        }
        ActivoEmpresaForm.mostrar(escena.getWindow(), servicio, categoria, null, id -> FichaActivoView.mostrar(escena, servicio, id));
    }

}
