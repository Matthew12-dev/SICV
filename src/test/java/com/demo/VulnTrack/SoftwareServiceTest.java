package com.demo.VulnTrack;
import com.demo.VulnTrack.service.ISoftwareService;
import com.demo.VulnTrack.repository.SoftwareRepositoryMemoria;
import com.demo.VulnTrack.service.SoftwareService;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SoftwareServiceTest {
    @Test void crudValidaYNoPermiteCambiarActivo() {
        SoftwareRepositoryMemoria repo = new SoftwareRepositoryMemoria();
        ISoftwareService s = new SoftwareService(repo);
        assertThrows(IllegalArgumentException.class, () -> s.registrar(1, null, "x", "1", "Activo"));
        assertThrows(IllegalArgumentException.class, () -> s.registrar(1, CategoriaSoftware.OS, " ", "1", "Activo"));
        assertThrows(IllegalArgumentException.class, () -> s.registrar(1, CategoriaSoftware.OS, "x".repeat(256), "1", "Activo"));
        assertThrows(IllegalArgumentException.class, () -> s.registrar(1, CategoriaSoftware.OS, "x", "", "Activo"));
        assertThrows(IllegalArgumentException.class, () -> s.registrar(1, CategoriaSoftware.OS, "x", "1", " "));
        Software a = s.registrar(1, CategoriaSoftware.OS, " Linux ", " 1 ", " Activo ");
        assertEquals("Linux", a.nombre()); assertTrue(a.swId() > 0);
        assertThrows(IllegalArgumentException.class, () -> s.editar(2, a.swId(), CategoriaSoftware.FIRMWARE, "x", "2", "Activo"));
        assertThrows(IllegalArgumentException.class, () -> s.eliminar(2, a.swId()));
        Software editado = s.editar(1, a.swId(), CategoriaSoftware.APLICACION, "Editor", "2", "Pendiente");
        assertEquals(a.swId(), editado.swId()); assertEquals(editado, repo.listarPorActivo(1).getFirst());
        assertTrue(repo.listarPorActivo(2).isEmpty());
        s.eliminar(1, a.swId()); assertTrue(repo.listarPorActivo(1).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> s.eliminar(1, a.swId()));
    }
}
