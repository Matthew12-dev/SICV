package com.demo.VulnTrack;
import com.demo.VulnTrack.service.IInventarioService;
import com.demo.VulnTrack.repository.ActivoRepositoryMemoria;
import com.demo.VulnTrack.service.InventarioService;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InventarioServiceTest {
    @Test void registraEditaEliminaYValida() {
        IInventarioService s = new InventarioService(new ActivoRepositoryMemoria());
        Activo a = s.registrar(" host ", "192.168.1.5", TipoActivo.SERVIDOR, " Ana ",
                "aa-bb-cc-dd-ee-ff", " SN01 ", " TI ", " TI-001 ");
        assertEquals("AA:BB:CC:DD:EE:FF", a.direccionMac());
        assertEquals("SN01", a.serial()); assertEquals("TI-001", a.areaId());
        Activo editado = s.editar(a.id(), "router", a.direccionIp(), TipoActivo.ROUTER,
                "Luis", "", "SN02", "Finanzas", "002");
        assertEquals(a.id(), editado.id()); assertEquals(editado, s.listar().getFirst());
        assertEquals("Finanzas", editado.area());
        Activo otro = s.registrar("otro", "192.168.1.6", TipoActivo.SWITCH, "Ana");
        assertThrows(IllegalArgumentException.class, () -> s.editar(a.id(), "x", otro.direccionIp(),
                TipoActivo.SWITCH, "Ana", "", "", "", ""));
        assertThrows(IllegalArgumentException.class, () -> s.registrar("x", "192.168.1.7",
                TipoActivo.SWITCH, "Ana", "MAC inválida", "", "", ""));
        assertThrows(IllegalArgumentException.class, () -> s.registrar("x", "192.168.1.7",
                TipoActivo.SWITCH, "Ana", "", "x".repeat(101), "", ""));
        s.eliminar(a.id()); assertEquals(1, s.listar().size());
        assertThrows(IllegalArgumentException.class, () -> s.eliminar(a.id()));
        assertThrows(IllegalArgumentException.class, () -> s.editar(a.id(), "x", "192.168.1.9",
                TipoActivo.SWITCH, "Ana", "", "", "", ""));
    }
}
