package com.demo.VulnTrack;
import com.demo.VulnTrack.service.IVulnerabilidadService;
import com.demo.VulnTrack.service.ISoftwareService;
import com.demo.VulnTrack.service.IInventarioService;
import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.repository.ActivoRepositoryMemoria;
import com.demo.VulnTrack.repository.SoftwareRepositoryMemoria;
import com.demo.VulnTrack.service.InventarioService;
import com.demo.VulnTrack.service.SoftwareService;
import com.demo.VulnTrack.service.VulnerabilidadService;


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
    @org.junit.jupiter.api.BeforeEach void cuentaPrueba(){Sesion.iniciar(new Cuenta(2,"tecnico","Técnico","tecnico@vulntrack.test",Rol.TECNICO,true,false,""));}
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
 vista.setControllerFactory(AppContext.getInstance()::getController);
            Parent raiz = vista.load();
            new Scene(raiz).getRoot().applyCss();
            ((InventarioController) vista.getController()).configurar(new InventarioService(repository));
            return vista;
        });
        esperar(() -> !((Parent) loader.getNamespace().get("herramientas")).isDisabled());
        fx(() -> {
            TableView<?> tabla = (TableView<?>) loader.getNamespace().get("tabla");
            assertEquals(2, tabla.getItems().size());
            assertEquals(9, tabla.getColumns().size());
            Button editar = (Button) loader.getNamespace().get("editar");
            Button eliminar = (Button) loader.getNamespace().get("eliminar");
            Button softwares = (Button) loader.getNamespace().get("verSoftwares");
            assertTrue(softwares.isDisabled());
            assertTrue(editar.isDisabled()); assertTrue(eliminar.isDisabled());
            tabla.getSelectionModel().select(0);
            assertFalse(softwares.isDisabled());
            assertFalse(editar.isDisabled()); assertFalse(eliminar.isDisabled());
            assertEquals("servidor-uno", tabla.getColumns().get(3).getCellObservableValue(0).getValue());
            ((TextField) loader.getNamespace().get("buscar")).setText("Luis");
            assertEquals(1, tabla.getItems().size());
            CheckBox modoOscuro = (CheckBox) loader.getNamespace().get("modoOscuro");
            assertTrue(modoOscuro.isSelected());
            assertTrue(((Parent) loader.getRoot()).getStyleClass().contains("modo-oscuro"));
            modoOscuro.fire();
            assertFalse(((Parent) loader.getRoot()).getStyleClass().contains("modo-oscuro"));
            modoOscuro.fire();
            assertTrue(((Parent) loader.getRoot()).getStyleClass().contains("modo-oscuro"));
            return null;
        });
    }

    @Test void formularioValidaYGuarda() throws Exception {
        IInventarioService service = new InventarioService(new ActivoRepositoryMemoria());
        FXMLLoader loader = fx(() -> {
            FXMLLoader vista = new FXMLLoader(HelloApplication.class.getResource("agregar-activo-view.fxml"));
 vista.setControllerFactory(AppContext.getInstance()::getController);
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
            assertEquals(10, tipo.getItems().size());
            tipo.setValue(TipoActivo.SERVIDOR);
            ((TextField) loader.getNamespace().get("responsable")).setText("Ana");
            ((TextField) loader.getNamespace().get("mac")).setText("aa-bb-cc-dd-ee-ff");
            ((TextField) loader.getNamespace().get("serial")).setText("SN-UI");
            ((TextField) loader.getNamespace().get("area")).setText("Tecnología");
            ((TextField) loader.getNamespace().get("areaId")).setText("TI-001");
            guardar(loader).fire();
            return null;
        });
        esperar(() -> !guardar(loader).isDisabled());
        fx(() -> {
            assertEquals("AA:BB:CC:DD:EE:FF", service.listar().getFirst().direccionMac());
            assertEquals("SN-UI", service.listar().getFirst().serial());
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

    @Test void formularioEdicionPrecargaYActualiza() throws Exception {
        IInventarioService service = new InventarioService(new ActivoRepositoryMemoria());
        Activo original = service.registrar("original", "192.168.5.10", TipoActivo.SERVIDOR,
                "Ana", "AA:BB:CC:DD:EE:01", "SN01", "TI", "001");
        FXMLLoader loader = fx(() -> {
            FXMLLoader vista = new FXMLLoader(HelloApplication.class.getResource("agregar-activo-view.fxml"));
 vista.setControllerFactory(AppContext.getInstance()::getController);
            DialogPane panel = vista.load();
            Dialog<Activo> dialogo = new Dialog<>(); dialogo.setDialogPane(panel);
            ((AgregarActivoController) vista.getController()).configurar(dialogo, service, original);
            assertEquals("SN01", ((TextField) vista.getNamespace().get("serial")).getText());
            assertEquals("001", ((TextField) vista.getNamespace().get("areaId")).getText());
            ((TextField) vista.getNamespace().get("serial")).setText("SN02");
            ((TextField) vista.getNamespace().get("area")).setText("Finanzas");
            guardar(vista).fire(); return vista;
        });
        esperar(() -> !guardar(loader).isDisabled());
        assertEquals(1, service.listar().size());
        assertEquals(original.id(), service.listar().getFirst().id());
        assertEquals("SN02", service.listar().getFirst().serial());
        assertEquals("Finanzas", service.listar().getFirst().area());
    }

    @Test void softwaresCargaFiltraYRespetaActivo() throws Exception {
        Activo seleccionado = new Activo(42, "servidor", "192.168.1.42", TipoActivo.SERVIDOR, "Ana");
        FXMLLoader loader = fx(() -> {
            FXMLLoader vista = new FXMLLoader(HelloApplication.class.getResource("softwares-view.fxml"));
 vista.setControllerFactory(AppContext.getInstance()::getController);
            Parent raiz = vista.load(); new Scene(raiz).getRoot().applyCss();
            ((SoftwaresController) vista.getController()).configurar(seleccionado, id -> {
                assertEquals(42, id);
                return java.util.List.of(new Software(id, 1, CategoriaSoftware.OS, "Linux", "1", "Activo"),
                        new Software(id, 2, CategoriaSoftware.APLICACION, "Editor", "2", "Pendiente"));
            });
            return vista;
        });
        esperar(() -> !((Button) loader.getNamespace().get("actualizar")).isDisabled());
        fx(() -> {
            TableView<?> tabla = (TableView<?>) loader.getNamespace().get("tabla");
            assertFalse(tabla.isEditable()); assertEquals(2, tabla.getItems().size());
            assertEquals(java.util.List.of("ID", "SW-ID", "Categoría", "Nombre", "Versión", "Estado"),
                    tabla.getColumns().stream().map(TableColumn::getText).toList());
            assertEquals("42", tabla.getColumns().getFirst().getCellObservableValue(0).getValue());
            assertEquals("1", tabla.getColumns().get(1).getCellObservableValue(0).getValue());
            ((TextField) loader.getNamespace().get("buscar")).setText("editor");
            assertEquals(1, tabla.getItems().size());
            return null;
        });
    }

    @Test void softwaresInformaVacioYPermiteReintentarTrasError() throws Exception {
        java.util.concurrent.atomic.AtomicInteger intentos = new java.util.concurrent.atomic.AtomicInteger();
        FXMLLoader loader = fx(() -> {
            FXMLLoader vista = new FXMLLoader(HelloApplication.class.getResource("softwares-view.fxml"));
 vista.setControllerFactory(AppContext.getInstance()::getController);
            vista.load();
            ((SoftwaresController) vista.getController()).configurar(
                    new Activo(1, "equipo", "192.168.1.1", TipoActivo.COMPUTADORA, "Ana"), id -> {
                        if (intentos.getAndIncrement() == 0) throw new PersistenciaException("Sin conexión", null);
                        return java.util.List.of();
                    });
            return vista;
        });
        esperar(() -> !((Button) loader.getNamespace().get("actualizar")).isDisabled());
        fx(() -> {
            assertEquals("Sin conexión", ((Label) loader.getNamespace().get("aviso")).getText());
            ((Button) loader.getNamespace().get("actualizar")).fire(); return null;
        });
        esperar(() -> !((Button) loader.getNamespace().get("actualizar")).isDisabled());
        fx(() -> {
            assertEquals("Este activo no tiene software inventariado.",
                    ((Label) loader.getNamespace().get("aviso")).getText());
            return null;
        });
    }

    @Test void navegaEnMismaVentanaConservaVistasYDescartaRamaAnterior() throws Exception {
        fx(() -> {
            FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource("inventario-view.fxml"));
 loader.setControllerFactory(AppContext.getInstance()::getController);
            Parent inventario = loader.load();
            Scene scene = new Scene(inventario);
            NavegacionVistas navegacion = NavegacionVistas.obtener(scene);
            ((InventarioController) loader.getController()).configurarNavegacion(navegacion);
            Button atrasInventario = (Button) loader.getNamespace().get("atras");
            Button adelanteInventario = (Button) loader.getNamespace().get("adelante");
            assertTrue(atrasInventario.isDisabled()); assertTrue(adelanteInventario.isDisabled());
            ((TextField) loader.getNamespace().get("buscar")).setText("filtro inventario");
            Activo a = new Activo(1, "equipo-uno", "192.168.1.1", TipoActivo.SERVIDOR, "Ana");
            SoftwaresView.mostrar(scene, a, id -> java.util.List.of());
            Parent softwares = scene.getRoot();
            assertNotSame(inventario, softwares); assertSame(scene, softwares.getScene());
            assertTrue(softwares.getStyleClass().contains("modo-oscuro"));
            Button atras = (Button) softwares.lookup("#atras");
            Button adelante = (Button) softwares.lookup("#adelante");
            assertFalse(atras.isDisabled()); assertTrue(adelante.isDisabled());
            ((TextField) softwares.lookup("#buscar")).setText("filtro software");
            atras.fire();
            assertSame(inventario, scene.getRoot());
            assertEquals("filtro inventario", ((TextField) loader.getNamespace().get("buscar")).getText());
            assertTrue(atrasInventario.isDisabled()); assertFalse(adelanteInventario.isDisabled());
            ((CheckBox) loader.getNamespace().get("modoOscuro")).fire();
            adelanteInventario.fire();
            assertSame(softwares, scene.getRoot());
            assertFalse(softwares.getStyleClass().contains("modo-oscuro"));
            assertEquals("filtro software", ((TextField) softwares.lookup("#buscar")).getText());
            atras.fire();
            Activo b = new Activo(2, "equipo-dos", "192.168.1.2", TipoActivo.SWITCH, "Luis");
            SoftwaresView.mostrar(scene, b, id -> java.util.List.of());
            Parent nueva = scene.getRoot();
            assertNotSame(softwares, nueva);
            assertTrue(((Label) nueva.lookup("#activo")).getText().contains("equipo-dos"));
            assertTrue(((Button) nueva.lookup("#adelante")).isDisabled());
            ((Button) nueva.lookup("#atras")).fire();
            adelanteInventario.fire();
            assertSame(nueva, scene.getRoot());
            javafx.event.Event.fireEvent(nueva, new javafx.scene.input.KeyEvent(
                    javafx.scene.input.KeyEvent.KEY_PRESSED, "", "", javafx.scene.input.KeyCode.ESCAPE,
                    false, false, false, false));
            assertSame(inventario, scene.getRoot());
            assertFalse(adelanteInventario.isDisabled());
            return null;
        });
    }

    @Test void vistaUnificadaMuestraTodasYFiltraCategoria() throws Exception {
        FXMLLoader loader = fx(() -> {
            FXMLLoader vista = new FXMLLoader(HelloApplication.class.getResource("softwares-view.fxml"));
 vista.setControllerFactory(AppContext.getInstance()::getController);
            vista.load();
            ((SoftwaresController) vista.getController()).configurar(
                    new Activo(9, "router", "192.168.1.9", TipoActivo.ROUTER, "Ana"), id -> {
                        assertEquals(9, id);
                        return java.util.List.of(new Software(id, 1, CategoriaSoftware.APLICACION, "Editor", "1", "Activo"),
                                new Software(id, 2, CategoriaSoftware.FIRMWARE, "Firmware router", "2", "Activo"));
                    });
            return vista;
        });
        esperar(() -> !((Button) loader.getNamespace().get("actualizar")).isDisabled());
        fx(() -> {
            TableView<?> tabla = (TableView<?>) loader.getNamespace().get("tabla");
            assertEquals(2, tabla.getItems().size());
            @SuppressWarnings("unchecked") ComboBox<String> filtro = (ComboBox<String>) loader.getNamespace().get("categoria");
            assertEquals(java.util.List.of("Todas", "OS", "FIRMWARE", "APLICACIÓN", "CONTROLADOR", "ANTIVIRUS", "UTILIDAD", "OTRO"), filtro.getItems());
            filtro.setValue("FIRMWARE");
            assertEquals(1, tabla.getItems().size());
            assertEquals("Categoría", tabla.getColumns().get(2).getText());
            assertEquals("FIRMWARE", tabla.getColumns().get(2).getCellObservableValue(0).getValue());
            assertEquals("VulnTrack · Software", ((Label) loader.getNamespace().get("titulo")).getText());
            return null;
        });
    }

    @Test void enterYDobleClicAbrenSoftwareSoloEnActivosValidos() throws Exception {
        FXMLLoader loader = fx(() -> {
            FXMLLoader vista = new FXMLLoader(HelloApplication.class.getResource("inventario-view.fxml"));
 vista.setControllerFactory(AppContext.getInstance()::getController);
            vista.load();
            ActivoRepositoryMemoria repo = new ActivoRepositoryMemoria();
            repo.guardar("equipo", "192.168.1.1", TipoActivo.SERVIDOR, "Ana");
            ((InventarioController) vista.getController()).configurar(new InventarioService(repo));
            return vista;
        });
        esperar(() -> !((Parent) loader.getNamespace().get("herramientas")).isDisabled());
        fx(() -> {
            @SuppressWarnings("unchecked") TableView<Activo> tabla = (TableView<Activo>) loader.getNamespace().get("tabla");
            java.util.concurrent.atomic.AtomicInteger aperturas = new java.util.concurrent.atomic.AtomicInteger();
            ((Button) loader.getNamespace().get("verSoftwares")).setOnAction(e -> aperturas.incrementAndGet());
            java.util.function.Supplier<javafx.scene.input.KeyEvent> enter = () -> new javafx.scene.input.KeyEvent(
                    javafx.scene.input.KeyEvent.KEY_PRESSED, "", "", javafx.scene.input.KeyCode.ENTER,
                    false, false, false, false);
            tabla.getOnKeyPressed().handle(enter.get()); assertEquals(0, aperturas.get());
            tabla.getSelectionModel().selectFirst();
            tabla.getOnKeyPressed().handle(enter.get()); assertEquals(1, aperturas.get());
            TableRow<Activo> fila = tabla.getRowFactory().call(tabla);
            fila.updateTableView(tabla); fila.updateIndex(0);
            assertFalse(fila.isEmpty());
            java.util.function.Supplier<javafx.scene.input.MouseEvent> dobleClic = () -> new javafx.scene.input.MouseEvent(
                    javafx.scene.input.MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0,
                    javafx.scene.input.MouseButton.PRIMARY, 2, false, false, false, false,
                    false, false, false, false, false, true, null);
            fila.getOnMouseClicked().handle(dobleClic.get()); assertEquals(2, aperturas.get());
            fila.updateIndex(-1);
            fila.getOnMouseClicked().handle(dobleClic.get()); assertEquals(2, aperturas.get());
            return null;
        });
    }

    @Test void formularioSoftwareValidaRegistraYEdita() throws Exception {
        SoftwareRepositoryMemoria repo = new SoftwareRepositoryMemoria();
        ISoftwareService service = new SoftwareService(repo);
        FXMLLoader loader = fx(() -> {
            FXMLLoader vista = new FXMLLoader(HelloApplication.class.getResource("software-form-view.fxml"));
 vista.setControllerFactory(AppContext.getInstance()::getController);
            DialogPane panel = vista.load();
            Dialog<Software> dialogo = new Dialog<>(); dialogo.setDialogPane(panel);
            ((SoftwareFormController) vista.getController()).configurar(dialogo, service, 10, null);
            guardar(vista).fire(); return vista;
        });
        esperar(() -> !guardar(loader).isDisabled());
        fx(() -> {
            assertTrue(((Label) loader.getNamespace().get("error")).getText().contains("categoría"));
            @SuppressWarnings("unchecked") ComboBox<CategoriaSoftware> categoria = (ComboBox<CategoriaSoftware>) loader.getNamespace().get("categoria");
            assertEquals(7, categoria.getItems().size()); categoria.setValue(CategoriaSoftware.OS);
            ((TextField) loader.getNamespace().get("nombre")).setText("Linux");
            ((TextField) loader.getNamespace().get("version")).setText("1.0");
            ((TextField) loader.getNamespace().get("estado")).setText("Activo");
            guardar(loader).fire(); return null;
        });
        esperar(() -> !guardar(loader).isDisabled());
        Software original = repo.listarPorActivo(10).getFirst();
        FXMLLoader edicion = fx(() -> {
            FXMLLoader vista = new FXMLLoader(HelloApplication.class.getResource("software-form-view.fxml"));
 vista.setControllerFactory(AppContext.getInstance()::getController);
            DialogPane panel = vista.load(); Dialog<Software> dialogo = new Dialog<>(); dialogo.setDialogPane(panel);
            ((SoftwareFormController) vista.getController()).configurar(dialogo, service, 10, original);
            assertEquals("Linux", ((TextField) vista.getNamespace().get("nombre")).getText());
            assertEquals(CategoriaSoftware.OS, ((ComboBox<?>) vista.getNamespace().get("categoria")).getValue());
            ((TextField) vista.getNamespace().get("version")).setText("2.0");
            guardar(vista).fire(); return vista;
        });
        esperar(() -> !guardar(edicion).isDisabled());
        assertEquals(1, repo.listarPorActivo(10).size());
        assertEquals(original.swId(), repo.listarPorActivo(10).getFirst().swId());
        assertEquals("2.0", repo.listarPorActivo(10).getFirst().version());
    }

    @Test void eliminaSoftwareYActualizaTabla() throws Exception {
        SoftwareRepositoryMemoria repo = new SoftwareRepositoryMemoria();
        Software original = new SoftwareService(repo).registrar(10, CategoriaSoftware.FIRMWARE, "BIOS", "1", "Activo");
        FXMLLoader loader = fx(() -> {
            FXMLLoader vista = new FXMLLoader(HelloApplication.class.getResource("softwares-view.fxml"));
 vista.setControllerFactory(AppContext.getInstance()::getController); vista.load();
            ((SoftwaresController) vista.getController()).configurar(
                    new Activo(10, "host", "192.168.1.10", TipoActivo.SERVIDOR, "Ana"), repo);
            return vista;
        });
        esperar(() -> !((Button) loader.getNamespace().get("actualizar")).isDisabled());
        fx(() -> {
            TableView<?> tabla = (TableView<?>) loader.getNamespace().get("tabla");
            assertTrue(((Button) loader.getNamespace().get("editar")).isDisabled());
            tabla.getSelectionModel().selectFirst();
            assertFalse(((Button) loader.getNamespace().get("editar")).isDisabled());
            assertFalse(((Button) loader.getNamespace().get("eliminar")).isDisabled());
            ((SoftwaresController) loader.getController()).eliminarConfirmado(original); return null;
        });
        esperar(() -> !((Button) loader.getNamespace().get("actualizar")).isDisabled());
        fx(() -> {
            assertTrue(((TableView<?>) loader.getNamespace().get("tabla")).getItems().isEmpty());
            assertTrue(((Button) loader.getNamespace().get("eliminar")).isDisabled());
            return null;
        });
        assertTrue(repo.listarPorActivo(10).isEmpty());
    }

    @Test void vulnerabilidadesCargaTablaYNavegaTresNiveles() throws Exception {
        VulnerabilidadRepositoryPrueba repo=new VulnerabilidadRepositoryPrueba();
        new VulnerabilidadService(repo).guardar(7,0,"CVE-2026-12345","CWE-79","Prueba",Severidad.ALTA,"8.1",EstadoVulnerabilidad.NO_MITIGADO,java.time.LocalDate.of(2026,10,28));
        Scene scene=fx(()->{
            FXMLLoader loader=new FXMLLoader(HelloApplication.class.getResource("inventario-view.fxml"));
 loader.setControllerFactory(AppContext.getInstance()::getController);Parent inventario=loader.load();
            Scene sc=new Scene(inventario);NavegacionVistas nav=NavegacionVistas.obtener(sc);
            ((InventarioController)loader.getController()).configurarNavegacion(nav);
            SoftwaresView.mostrar(sc,new Activo(1,"host","192.168.1.1",TipoActivo.SERVIDOR,"Ana"),id->java.util.List.of());
            Parent software=sc.getRoot();
            VulnerabilidadesView.mostrar(sc,new Software(1,7,CategoriaSoftware.OS,"Sistema","1","Activo"),repo);
            assertNotSame(software,sc.getRoot());assertTrue(sc.getRoot().getStyleClass().contains("modo-oscuro"));
            return sc;
        });
        esperar(()->!((Button)scene.getRoot().lookup("#actualizar")).isDisabled());
        fx(()->{
            Parent vulnerabilidades=scene.getRoot();TableView<?> tabla=(TableView<?>)vulnerabilidades.lookup("#tabla");
            assertEquals(java.util.List.of("V-ID","CVE","CWE","Título","Severidad","CVSS 4.0 Score","Estado","Fecha de detección"),tabla.getColumns().stream().map(TableColumn::getText).toList());
            assertEquals(1,tabla.getItems().size());assertTrue(((Button)vulnerabilidades.lookup("#editar")).isDisabled());
            tabla.getSelectionModel().selectFirst();assertFalse(((Button)vulnerabilidades.lookup("#editar")).isDisabled());
            assertEquals("NO MITIGADO",tabla.getColumns().get(6).getCellObservableValue(0).getValue());
            assertEquals("28/10/2026",tabla.getColumns().get(7).getCellObservableValue(0).getValue());
            ((TextField)vulnerabilidades.lookup("#buscar")).setText("inexistente");assertTrue(tabla.getItems().isEmpty());
            ((Button)vulnerabilidades.lookup("#atras")).fire();assertNotSame(vulnerabilidades,scene.getRoot());
            ((Button)scene.getRoot().lookup("#adelante")).fire();assertSame(vulnerabilidades,scene.getRoot());
            javafx.event.Event.fireEvent(vulnerabilidades,new javafx.scene.input.KeyEvent(javafx.scene.input.KeyEvent.KEY_PRESSED,"","",javafx.scene.input.KeyCode.ESCAPE,false,false,false,false));
            assertNotSame(vulnerabilidades,scene.getRoot());assertTrue(((Button)scene.getRoot().lookup("#atras")).isDisabled());
            return null;
        });
    }

    @Test void formularioVulnerabilidadRegistraEditaYElimina() throws Exception {
        VulnerabilidadRepositoryPrueba repo=new VulnerabilidadRepositoryPrueba();IVulnerabilidadService service=new VulnerabilidadService(repo);
        FXMLLoader form=fx(()->{
            FXMLLoader loader=new FXMLLoader(HelloApplication.class.getResource("vulnerabilidad-form-view.fxml"));
 loader.setControllerFactory(AppContext.getInstance()::getController);DialogPane panel=loader.load();
            Dialog<Vulnerabilidad> dialogo=new Dialog<>();dialogo.setDialogPane(panel);
            ((VulnerabilidadFormController)loader.getController()).configurar(dialogo,service,7,null);
            guardar(loader).fire();return loader;
        });
        esperar(()->!guardar(form).isDisabled());
        fx(()->{
            assertFalse(((Label)form.getNamespace().get("error")).getText().isEmpty());
            ((TextField)form.getNamespace().get("cve")).setText("CVE-2026-12345");
            ((TextField)form.getNamespace().get("cwe")).setText("CWE-79");
            ((TextField)form.getNamespace().get("titulo")).setText("Título de prueba");
            ((TextField)form.getNamespace().get("score")).setText("8.1");
            @SuppressWarnings("unchecked") ComboBox<Severidad> severidad=(ComboBox<Severidad>)form.getNamespace().get("severidad");severidad.setValue(Severidad.ALTA);
            guardar(form).fire();return null;
        });
        esperar(()->!guardar(form).isDisabled());
        fx(()->{assertFalse(repo.listar(7).isEmpty(),((Label)form.getNamespace().get("error")).getText());return null;});
        Vulnerabilidad original=repo.listar(7).getFirst();
        FXMLLoader edicion=fx(()->{
            FXMLLoader loader=new FXMLLoader(HelloApplication.class.getResource("vulnerabilidad-form-view.fxml"));
 loader.setControllerFactory(AppContext.getInstance()::getController);DialogPane panel=loader.load();Dialog<Vulnerabilidad> dialogo=new Dialog<>();dialogo.setDialogPane(panel);
            ((VulnerabilidadFormController)loader.getController()).configurar(dialogo,service,7,original);
            assertEquals(original.cve(),((TextField)loader.getNamespace().get("cve")).getText());
            @SuppressWarnings("unchecked") ComboBox<EstadoVulnerabilidad> estado=(ComboBox<EstadoVulnerabilidad>)loader.getNamespace().get("estado");
            assertEquals(java.util.List.of(EstadoVulnerabilidad.MITIGADO,EstadoVulnerabilidad.NO_MITIGADO),estado.getItems());estado.setValue(EstadoVulnerabilidad.MITIGADO);
            guardar(loader).fire();return loader;
        });
        esperar(()->!guardar(edicion).isDisabled());assertEquals(EstadoVulnerabilidad.MITIGADO,repo.listar(7).getFirst().estado());
        FXMLLoader vista=fx(()->{
            FXMLLoader loader=new FXMLLoader(HelloApplication.class.getResource("vulnerabilidades-view.fxml"));
 loader.setControllerFactory(AppContext.getInstance()::getController);loader.load();
            ((VulnerabilidadesController)loader.getController()).configurar(new Software(1,7,CategoriaSoftware.OS,"Sistema","1","Activo"),repo);return loader;
        });
        esperar(()->!((Button)vista.getNamespace().get("actualizar")).isDisabled());
        fx(()->{((VulnerabilidadesController)vista.getController()).eliminarConfirmado(repo.listar(7).getFirst());return null;});
        esperar(()->!((Button)vista.getNamespace().get("actualizar")).isDisabled());
        fx(()->{assertTrue(((TableView<?>)vista.getNamespace().get("tabla")).getItems().isEmpty());return null;});
        assertTrue(repo.listar(7).isEmpty());
    }

    @Test void consultaNvdEligeFuenteYConservaEstadoFecha() throws Exception {
        VulnerabilidadRepositoryPrueba repo=new VulnerabilidadRepositoryPrueba();
        FXMLLoader loader=fx(()->{
            FXMLLoader vista=new FXMLLoader(HelloApplication.class.getResource("vulnerabilidad-form-view.fxml"));
 vista.setControllerFactory(AppContext.getInstance()::getController);
            DialogPane panel=vista.load();Dialog<Vulnerabilidad> dialogo=new Dialog<>();dialogo.setDialogPane(panel);
            VulnerabilidadFormController controller=vista.getController();
            controller.configurarCliente(codigo->NvdCveClient.interpretar(codigo,NvdCveClientTest.json(
                    NvdCveClientTest.metrica("cna@example.org","Primary","8.1","HIGH")+","+
                    NvdCveClientTest.metrica("nvd@nist.gov","Secondary","9.8","CRITICAL"))));
            controller.configurar(dialogo,new VulnerabilidadService(repo),7,null);
            ((TextField)vista.getNamespace().get("cve")).setText("CVE-2024-3094");
            ((TextField)vista.getNamespace().get("titulo")).setText("Título manual");
            @SuppressWarnings("unchecked") ComboBox<EstadoVulnerabilidad> estado=(ComboBox<EstadoVulnerabilidad>)vista.getNamespace().get("estado");estado.setValue(EstadoVulnerabilidad.MITIGADO);
            ((DatePicker)vista.getNamespace().get("fecha")).setValue(java.time.LocalDate.of(2026,1,2));
            ((Button)vista.getNamespace().get("consultar")).fire();assertTrue(guardar(vista).isDisabled());return vista;
        });
        esperar(()->!((Parent)loader.getNamespace().get("formulario")).isDisabled());
        fx(()->{
            @SuppressWarnings("unchecked") ComboBox<EvaluacionCvss> evaluaciones=(ComboBox<EvaluacionCvss>)loader.getNamespace().get("evaluaciones");
            assertEquals(2,evaluaciones.getItems().size());assertNull(evaluaciones.getValue());
            evaluaciones.getSelectionModel().select(1);
            assertEquals("9.8",((TextField)loader.getNamespace().get("score")).getText());
            assertEquals(Severidad.CRITICA,((ComboBox<?>)loader.getNamespace().get("severidad")).getValue());
            assertEquals(EstadoVulnerabilidad.MITIGADO,((ComboBox<?>)loader.getNamespace().get("estado")).getValue());
            assertEquals(java.time.LocalDate.of(2026,1,2),((DatePicker)loader.getNamespace().get("fecha")).getValue());
            assertEquals("CWE-79",((TextField)loader.getNamespace().get("cwe")).getText());
            guardar(loader).fire();return null;
        });
        esperar(()->!guardar(loader).isDisabled());
        Vulnerabilidad guardada=repo.listar(7).getFirst();assertEquals("nvd@nist.gov",guardada.procedencia().fuente());
        assertEquals(NvdCveClientTest.VECTOR,guardada.procedencia().vector());
    }

    @Test void consultaSinV40PermiteGuardarSinScoreYEdicionManualBorraOrigen() throws Exception {
        VulnerabilidadRepositoryPrueba repo=new VulnerabilidadRepositoryPrueba();
        FXMLLoader loader=fx(()->{
            FXMLLoader vista=new FXMLLoader(HelloApplication.class.getResource("vulnerabilidad-form-view.fxml"));
 vista.setControllerFactory(AppContext.getInstance()::getController);DialogPane panel=vista.load();
            Dialog<Vulnerabilidad> dialogo=new Dialog<>();dialogo.setDialogPane(panel);
            VulnerabilidadFormController controller=vista.getController();
            controller.configurarCliente(codigo->NvdCveClient.interpretar(codigo,NvdCveClientTest.json("")));
            controller.configurar(dialogo,new VulnerabilidadService(repo),7,null);
            ((TextField)vista.getNamespace().get("cve")).setText("CVE-2024-3094");
            ((TextField)vista.getNamespace().get("titulo")).setText("Pendiente de evaluación");
            ((Button)vista.getNamespace().get("consultar")).fire();return vista;
        });
        esperar(()->!((Parent)loader.getNamespace().get("formulario")).isDisabled());
        fx(()->{
            assertTrue(((Label)loader.getNamespace().get("consultaInfo")).getText().contains("Sin evaluación CVSS 4.0"));
            assertEquals("",((TextField)loader.getNamespace().get("score")).getText());guardar(loader).fire();return null;
        });
        esperar(()->!guardar(loader).isDisabled());assertNull(repo.listar(7).getFirst().score());
        fx(()->{
            FXMLLoader vista=new FXMLLoader(HelloApplication.class.getResource("vulnerabilidad-form-view.fxml"));
 vista.setControllerFactory(AppContext.getInstance()::getController);DialogPane panel=vista.load();
            Dialog<Vulnerabilidad> dialogo=new Dialog<>();dialogo.setDialogPane(panel);
            CvssProcedencia procedencia=new CvssProcedencia("4.0",NvdCveClientTest.VECTOR,"cna","Primary",java.time.Instant.now());
            Vulnerabilidad original=new Vulnerabilidad(5,5,7,"CVE-2024-3094","","Prueba",Severidad.ALTA,new java.math.BigDecimal("8.1"),EstadoVulnerabilidad.NO_MITIGADO,java.time.LocalDate.now(),procedencia);
            ((VulnerabilidadFormController)vista.getController()).configurar(dialogo,new VulnerabilidadService(repo),7,original);
            assertFalse(((TextArea)vista.getNamespace().get("vector")).getText().isEmpty());
            ((TextField)vista.getNamespace().get("score")).setText("7.0");
            assertEquals("",((TextArea)vista.getNamespace().get("vector")).getText());
            assertTrue(((Label)vista.getNamespace().get("procedenciaInfo")).getText().contains("manual"));return null;
        });
    }

    @Test void loginUsaCamposDeCredencialesYSinSelectorDeRol() throws Exception {
        fx(()->{
            Sesion.cerrar();FXMLLoader l=new FXMLLoader(HelloApplication.class.getResource("login-view.fxml"));
 l.setControllerFactory(AppContext.getInstance()::getController);Parent root=l.load();
            assertTrue(l.getController() instanceof LoginController);assertTrue(root.getStyleClass().contains("modo-oscuro"));
            assertTrue(l.getNamespace().get("clave") instanceof PasswordField);assertFalse(l.getNamespace().containsKey("rol"));
            return null;
        });
    }
    @Test void usuarioTieneVistasSoloLecturaYEspecialistaNoGestionaInventario() throws Exception {
        fx(()->{
            Sesion.iniciar(new Cuenta(1,"usuario","Usuario","usuario@vulntrack.test",Rol.USUARIO,false,false,""));
            FXMLLoader a=new FXMLLoader(HelloApplication.class.getResource("inventario-view.fxml"));
 a.setControllerFactory(AppContext.getInstance()::getController);a.load();assertTrue(((Button)a.getNamespace().get("agregar")).isDisabled());
            FXMLLoader v=new FXMLLoader(HelloApplication.class.getResource("vulnerabilidades-view.fxml"));
 v.setControllerFactory(AppContext.getInstance()::getController);v.load();assertTrue(((Button)v.getNamespace().get("agregar")).isDisabled());assertTrue(((Button)v.getNamespace().get("solicitarTicket")).isDisabled());
            FXMLLoader lecturaSw=new FXMLLoader(HelloApplication.class.getResource("softwares-view.fxml"));
 lecturaSw.setControllerFactory(AppContext.getInstance()::getController);lecturaSw.load();
            for(FXMLLoader vista:java.util.List.of(a,lecturaSw,v)){
                for(String accion:java.util.List.of("agregar","editar","eliminar")){
                    Button boton=(Button)vista.getNamespace().get(accion);
                    assertTrue(boton.isDisabled());assertFalse(boton.isVisible());assertFalse(boton.isManaged());
                }
                assertFalse(((TableView<?>)vista.getNamespace().get("tabla")).isDisabled());
                assertFalse(((TextField)vista.getNamespace().get("buscar")).isDisabled());
            }
            @SuppressWarnings("unchecked") TableView<Activo> activos=(TableView<Activo>)a.getNamespace().get("tabla");
            ActivoRepositoryMemoria memoria=new ActivoRepositoryMemoria();
            activos.setItems(javafx.collections.FXCollections.observableArrayList(memoria.guardar("consulta","192.168.1.20",TipoActivo.COMPUTADORA,"Usuario")));
            activos.getSelectionModel().selectFirst();
            assertFalse(((Button)a.getNamespace().get("verSoftwares")).isDisabled());
            @SuppressWarnings("unchecked") TableView<Software> instalaciones=(TableView<Software>)lecturaSw.getNamespace().get("tabla");
            instalaciones.setItems(javafx.collections.FXCollections.observableArrayList(new Software(1,1,CategoriaSoftware.OS,"Sistema","1","Activo")));
            instalaciones.getSelectionModel().selectFirst();
            assertFalse(((Button)lecturaSw.getNamespace().get("verVulnerabilidades")).isDisabled());
            Sesion.iniciar(new Cuenta(3,"especialista","Especialista","especialista@vulntrack.test",Rol.ESPECIALISTA,false,false,"Seguridad"));
            FXMLLoader sw=new FXMLLoader(HelloApplication.class.getResource("softwares-view.fxml"));
 sw.setControllerFactory(AppContext.getInstance()::getController);sw.load();assertTrue(((Button)sw.getNamespace().get("agregar")).isDisabled());
            FXMLLoader vi=new FXMLLoader(HelloApplication.class.getResource("vulnerabilidades-view.fxml"));
 vi.setControllerFactory(AppContext.getInstance()::getController);vi.load();assertFalse(((Button)vi.getNamespace().get("agregar")).isDisabled());
            FXMLLoader tickets=new FXMLLoader(HelloApplication.class.getResource("tickets-view.fxml"));
 tickets.setControllerFactory(AppContext.getInstance()::getController);tickets.load();assertTrue(tickets.getController() instanceof TicketsController);
            return null;
        });
    }

    @Test void dialogoBloqueaCierreSoloMientrasGuardaYSeCierraAlTerminar() throws Exception {
        fx(() -> {
            Dialog<Void> dialogo = new Dialog<>();
            dialogo.getDialogPane().getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
            Ui.protegerEscritura(dialogo);
            dialogo.show();
            try {
                Button guardar = (Button)dialogo.getDialogPane().lookupButton(ButtonType.OK);
                guardar.setDisable(true);
                dialogo.close();
                assertTrue(dialogo.isShowing(), "No debe cerrar durante la escritura");
                assertTrue(dialogo.getDialogPane().getHeader().isVisible());
                Ui.finalizarEscritura(dialogo);
                assertFalse(dialogo.isShowing(), "Debe cerrar al completarse la escritura");
            } finally {
                dialogo.getDialogPane().lookupButton(ButtonType.OK).setDisable(false);
                dialogo.close();
            }
            return null;
        });
    }

    @Test void operacionLentaNoBloqueaLaInterfaz() throws Exception {
        CountDownLatch iniciada = new CountDownLatch(1), liberar = new CountDownLatch(1);
        CompletableFuture<Boolean> resultado = new CompletableFuture<>();
        fx(() -> {
            Ui.tarea(() -> {
                boolean segundoPlano = !Platform.isFxApplicationThread();
                iniciada.countDown();
                try { if (!liberar.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Sin liberar"); }
                catch (InterruptedException ex) { Thread.currentThread().interrupt(); throw new IllegalStateException(ex); }
                return segundoPlano;
            }, valor -> resultado.complete(valor && Platform.isFxApplicationThread()), resultado::completeExceptionally);
            return null;
        });
        try {
            assertTrue(iniciada.await(5, TimeUnit.SECONDS));
            assertTrue(fx(Platform::isFxApplicationThread), "La interfaz sigue atendiendo eventos mientras trabaja");
            assertFalse(resultado.isDone());
        } finally { liberar.countDown(); }
        assertTrue(resultado.get(5, TimeUnit.SECONDS));
    }

    @Test void tablasRepartenTodoElAnchoEnFullHdYAlRedimensionar() throws Exception {
        fx(() -> {
            for (String archivo : java.util.List.of("inventario-view.fxml", "softwares-view.fxml",
                    "vulnerabilidades-view.fxml", "tickets-view.fxml")) {
                FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource(archivo));
                loader.setControllerFactory(AppContext.getInstance()::getController);
                Parent root = loader.load();
                TableView<?> tabla = (TableView<?>) loader.getNamespace().get("tabla");
                verificarAnchos(root, tabla);
            }
            // La gestión de cuentas construye sus cinco columnas en Java.
            TableView<String> cuentas = new TableView<>();
            for (int i = 0; i < 5; i++) cuentas.getColumns().add(new TableColumn<>("Campo " + i));
            ColumnasUniformes.configurar(cuentas);
            for (int i = 0; i < 100; i++) cuentas.getItems().add("Cuenta " + i);
            verificarAnchos(new javafx.scene.layout.BorderPane(cuentas), cuentas);
            cuentas.getColumns().getFirst().setVisible(false);
            verificarAnchos(cuentas.getParent(), cuentas);
            return null;
        });
    }

    @Test void inicioDeSesionInformaCamposVaciosSinConsultarLaBase() throws Exception {
        fx(() -> {
            FXMLLoader loader = new FXMLLoader(HelloApplication.class.getResource("login-view.fxml"));
            loader.setControllerFactory(AppContext.getInstance()::getController);
            loader.load();
            TextField usuario = (TextField) loader.getNamespace().get("usuario");
            PasswordField clave = (PasswordField) loader.getNamespace().get("clave");
            Label error = (Label) loader.getNamespace().get("error");
            usuario.fireEvent(new javafx.event.ActionEvent());
            assertEquals("Ingresa tu usuario o correo.", error.getText());
            usuario.setText("tecnico");
            clave.fireEvent(new javafx.event.ActionEvent());
            assertEquals("Ingresa tu contraseña.", error.getText());
            return null;
        });
    }

    private void verificarAnchos(Parent root, TableView<?> tabla) {
        if (root.getScene() == null) new Scene(root, 1920, 1080);
        for (double ancho : new double[]{1920, 1280, 1920}) {
            root.resize(ancho, 1080);
            root.applyCss();
            root.layout();
            double disponible = new TableView.ResizeFeatures<>(tabla, null, 0.0).getContentWidth();
            assertTrue(disponible > 0);
            double esperado = disponible / tabla.getVisibleLeafColumns().size();
            double total = 0;
            for (var columna : tabla.getVisibleLeafColumns()) {
                assertEquals(esperado, columna.getWidth(), 1.1, columna.getText());
                total += columna.getWidth();
            }
            assertEquals(disponible, total, 1.1);
        }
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
