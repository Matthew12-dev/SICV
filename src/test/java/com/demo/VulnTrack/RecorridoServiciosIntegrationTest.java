package com.demo.VulnTrack;

import com.demo.VulnTrack.repository.ActivoRepositoryMemoria;
import com.demo.VulnTrack.repository.SoftwareRepositoryMemoria;
import com.demo.VulnTrack.service.InventarioService;
import com.demo.VulnTrack.service.SoftwareService;
import com.demo.VulnTrack.service.VulnerabilidadService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

/** Prueba de integración entre servicios usando repositorios de prueba en memoria.
 * No sustituye las pruebas de SQL Server ni prueba el flujo de tickets. */
class RecorridoServiciosIntegrationTest {
    @Test void vinculaHallazgosConLaInstalacionYNoLosMezclaEntreActivos() {
        var activos = new InventarioService(new ActivoRepositoryMemoria());
        var softwareRepo = new SoftwareRepositoryMemoria();
        var software = new SoftwareService(softwareRepo);
        var hallazgosRepo = new VulnerabilidadRepositoryPrueba();
        var hallazgos = new VulnerabilidadService(hallazgosRepo);
        var a = activos.registrar("servidor-a", "192.168.1.10", TipoActivo.SERVIDOR, "Soporte");
        var b = activos.registrar("servidor-b", "192.168.1.11", TipoActivo.SERVIDOR, "Soporte");
        var sa = software.registrar(a.id(), CategoriaSoftware.OS, "Sistema", "1", "Activo");
        var sb = software.registrar(b.id(), CategoriaSoftware.OS, "Sistema", "1", "Activo");
        var v = hallazgos.guardar(sa.swId(), 0, "cve-2026-12345", "", "Hallazgo",
                null, "", EstadoVulnerabilidad.NO_MITIGADO, LocalDate.of(2026, 1, 1));

        assertEquals(a.id(), softwareRepo.listarPorActivo(a.id()).getFirst().activoId());
        assertEquals(b.id(), softwareRepo.listarPorActivo(b.id()).getFirst().activoId());
        assertEquals(v, hallazgosRepo.listar(sa.swId()).getFirst());
        assertTrue(hallazgosRepo.listar(sb.swId()).isEmpty());
        assertNull(v.score());
        assertNull(v.severidad());
        assertThrows(IllegalArgumentException.class,
                () -> software.editar(b.id(), sa.swId(), CategoriaSoftware.OS, "Sistema", "2", "Activo"));
    }

    @Test void rechazaDatosInvalidosAntesDeGuardar() {
        var activosRepo = new ActivoRepositoryMemoria();
        var activos = new InventarioService(activosRepo);
        var hallazgosRepo = new VulnerabilidadRepositoryPrueba();
        var hallazgos = new VulnerabilidadService(hallazgosRepo);
        assertThrows(IllegalArgumentException.class,
                () -> activos.registrar("equipo", "999.1.1.1", TipoActivo.SERVIDOR, "TI"));
        assertTrue(activosRepo.listar().isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> hallazgos.guardar(1, 0, "CVE-no-valido", "", "Hallazgo",
                        null, "", EstadoVulnerabilidad.NO_MITIGADO, LocalDate.now()));
        assertTrue(hallazgosRepo.listar(1).isEmpty());
    }
}
