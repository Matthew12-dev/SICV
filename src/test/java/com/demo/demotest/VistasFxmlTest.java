package com.demo.demotest;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import static org.junit.jupiter.api.Assertions.*;

class VistasFxmlTest {
    @BeforeAll static void iniciar() throws Exception {
        CountDownLatch listo = new CountDownLatch(1);
        Platform.startup(() -> { Platform.setImplicitExit(false); listo.countDown(); });
        assertTrue(listo.await(10, TimeUnit.SECONDS));
    }

    @Test void cargaInventarioFiltraYCambiaTema() throws Exception {
        ActivoRepositoryMemoria repository = new ActivoRepositoryMemoria();
        repository.guardar("servidor-uno", "192.168.1.10", TipoActivo.SERVIDOR, "Ana");
        repository.guardar("equipo-dos", "192.168.1.11", TipoActivo.COMPUTADORA, "Luis");
        FXMLLoader loader = fx(() -> {
            FXMLLoader vista = new FXMLLoader(HelloApplication.class.getResource("inventario-view.fxml"));
            Parent raiz = vista.load();
            new Scene(raiz).getRoot().applyCss();
            ((InventarioController) vista.getController()).configurar(new InventarioService(repository));
            return vista;
        });
        esperar(() -> !((Parent) loader.getNamespace().get("herramientas")).isDisabled());
        fx(() -> {
            TableView<?> tabla = (TableView<?>) loader.getNamespace().get("tabla");
            assertEquals(2, tabla.getItems().size());
            assertEquals("servidor-uno", tabla.getColumns().get(1).getCellObservableValue(0).getValue());
            ((TextField) loader.getNamespace().get("buscar")).setText("Luis");
            assertEquals(1, tabla.getItems().size());
            ((CheckBox) loader.getNamespace().get("modoOscuro")).fire();
            assertTrue(((Parent) loader.getRoot()).getStyleClass().contains("modo-oscuro"));
            return null;
        });
    }

    @Test void formularioValidaYGuarda() throws Exception {
        InventarioService service = new InventarioService(new ActivoRepositoryMemoria());
        FXMLLoader loader = fx(() -> {
            FXMLLoader vista = new FXMLLoader(HelloApplication.class.getResource("agregar-activo-view.fxml"));
            DialogPane panel = vista.load();
            Dialog<Activo> dialogo = new Dialog<>();
            dialogo.setDialogPane(panel);
            ((AgregarActivoController) vista.getController()).configurar(dialogo, service);
            vista.getNamespace().put("dialogoPrueba", dialogo);
            return vista;
        });
        fx(() -> { guardar(loader).fire(); return null; });
        esperar(() -> !guardar(loader).isDisabled());
        fx(() -> {
            assertTrue(((Label) loader.getNamespace().get("error")).getText().contains("Complete los campos"));
            ((TextField) loader.getNamespace().get("hostname")).setText("servidor-prueba");
            ((TextField) loader.getNamespace().get("ip")).setText("192.168.1.50");
            @SuppressWarnings("unchecked") ComboBox<TipoActivo> tipo = (ComboBox<TipoActivo>) loader.getNamespace().get("tipo");
            assertEquals(4, tipo.getItems().size());
            tipo.setValue(TipoActivo.SERVIDOR);
            ((TextField) loader.getNamespace().get("responsable")).setText("Ana");
            guardar(loader).fire();
            return null;
        });
        esperar(() -> !guardar(loader).isDisabled());
        fx(() -> {
            assertEquals(service.listar().getFirst(), ((Dialog<?>) loader.getNamespace().get("dialogoPrueba")).getResult());
            guardar(loader).fire();
            return null;
        });
        esperar(() -> !guardar(loader).isDisabled());
        fx(() -> {
            assertEquals("La dirección IP ya está registrada.", ((Label) loader.getNamespace().get("error")).getText());
            assertEquals(1, service.listar().size());
            return null;
        });
    }

    private Button guardar(FXMLLoader loader) {
        return (Button) ((DialogPane) loader.getRoot()).lookupButton((ButtonType) loader.getNamespace().get("guardar"));
    }
    private static <T> T fx(Callable<T> accion) throws Exception {
        FutureTask<T> tarea = new FutureTask<>(accion);
        Platform.runLater(tarea);
        return tarea.get(10, TimeUnit.SECONDS);
    }
    private void esperar(BooleanSupplier condicion) throws Exception {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!fx(condicion::getAsBoolean)) {
            if (System.nanoTime() > limite) fail("La operación de la interfaz no terminó.");
            Thread.sleep(20);
        }
    }
}
