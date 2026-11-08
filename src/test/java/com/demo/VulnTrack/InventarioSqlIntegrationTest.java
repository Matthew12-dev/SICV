package com.demo.VulnTrack;
import com.demo.VulnTrack.service.IVulnerabilidadService;
import com.demo.VulnTrack.service.ISoftwareService;
import com.demo.VulnTrack.service.IInventarioService;
import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.config.DatabaseConfig;
import com.demo.VulnTrack.repository.ActivoRepository;
import com.demo.VulnTrack.repository.SoftwareRepository;
import com.demo.VulnTrack.repository.VulnerabilidadRepository;
import com.demo.VulnTrack.service.InventarioService;
import com.demo.VulnTrack.service.SoftwareService;
import com.demo.VulnTrack.service.VulnerabilidadService;


import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "VULNTRACK_SQL_INTEGRATION", matches = "true")
class InventarioSqlIntegrationTest {
    @org.junit.jupiter.api.BeforeEach void login(){AppContext.getInstance().getAutenticacionService().entrar("tecnico","Tecnico.Prueba2026!".toCharArray());}
    @org.junit.jupiter.api.AfterEach void logout(){Sesion.cerrar();}
    @Test void consultaSoftwareSinCoincidencias() {
        assertThrows(SecurityException.class,()->new SoftwareRepository(new DatabaseConfig()).listarPorActivo(-1));
    }

    @Test void softwareCrudAisladoPorActivo() throws Exception {
        IInventarioService inventario = new InventarioService(new ActivoRepository(new DatabaseConfig()));
        SoftwareRepository repo = new SoftwareRepository(new DatabaseConfig());
        ISoftwareService service = new SoftwareService(repo);
        long activo = 0, otro = 0;
        try {
            activo = inventario.registrar("software-test-" + UUID.randomUUID(), "198.18.254.251", TipoActivo.SERVIDOR, "Prueba").id();
            otro = inventario.registrar("software-test-" + UUID.randomUUID(), "198.18.254.252", TipoActivo.ROUTER, "Prueba").id();
            final long idActivo = activo, idOtro = otro;
            Software a = service.registrar(activo, CategoriaSoftware.OS, "Sistema áéñ", "1.0", "Activo");
            Software b = service.registrar(activo, CategoriaSoftware.FIRMWARE, "BIOS", "2.0", "Pendiente");
            assertEquals(2, repo.listarPorActivo(activo).size());
            assertTrue(repo.listarPorActivo(otro).isEmpty());
            assertThrows(IllegalArgumentException.class, () -> service.editar(idOtro, a.swId(), CategoriaSoftware.OS, "x", "x", "x"));
            assertThrows(IllegalArgumentException.class, () -> service.eliminar(idOtro, a.swId()));
            assertThrows(IllegalArgumentException.class, () -> inventario.eliminar(idActivo));
            for (CategoriaSoftware categoria : CategoriaSoftware.values()) {
                Software editado = service.editar(activo, a.swId(), categoria, "Actualizado áéñ", "3.0", "Activo");
                assertTrue(new SoftwareRepository(new DatabaseConfig()).listarPorActivo(activo).contains(editado));
            }
            service.eliminar(activo, a.swId());
            assertEquals(java.util.List.of(b), repo.listarPorActivo(activo));
            service.eliminar(activo, b.swId());
            assertThrows(SecurityException.class, () -> service.eliminar(idActivo, b.swId()));
        } finally {
            for (long id : new long[]{activo, otro}) {
                if (id <= 0) continue;
                for (Software software : repo.listarPorActivo(id)) service.eliminar(id, software.swId());
                inventario.eliminar(id);
            }
        }
    }

    @Test void vulnerabilidadesCrudComparteCveYAislaEstadoPorSoftware() throws Exception {
        IInventarioService inventario=new InventarioService(new ActivoRepository(new DatabaseConfig()));
        ISoftwareService softwares=new SoftwareService(new SoftwareRepository(new DatabaseConfig()));
        VulnerabilidadRepository repo=new VulnerabilidadRepository(new DatabaseConfig());IVulnerabilidadService service=new VulnerabilidadService(repo);
        long activo=0,definicion=0;Software a=null,b=null;String cve="CVE-2099-"+(UUID.randomUUID().getMostSignificantBits()>>>1);
        try{
            activo=inventario.registrar("vuln-test-"+UUID.randomUUID(),"198.18.254.250",TipoActivo.SERVIDOR,"Prueba").id();
            a=softwares.registrar(activo,CategoriaSoftware.OS,"Sistema","1","Activo");b=softwares.registrar(activo,CategoriaSoftware.APLICACION,"Aplicación","2","Activo");final Software sa=a,sb=b;
            java.time.LocalDate fecha=java.time.LocalDate.now();CvssProcedencia origen=new CvssProcedencia("4.0",NvdCveClientTest.VECTOR,"cna@example.org","Primary",java.time.Instant.now());
            Vulnerabilidad va=service.guardar(a.swId(),0,cve,"CWE-79","Prueba",Severidad.ALTA,"8.1",EstadoVulnerabilidad.NO_MITIGADO,fecha,origen);definicion=va.definicionId();assertEquals(va,repo.listar(a.swId()).getFirst());
            Vulnerabilidad vb=service.guardar(b.swId(),0,cve,"CWE-79","Prueba",Severidad.ALTA,"8.1",EstadoVulnerabilidad.NO_MITIGADO,fecha);assertEquals(va.definicionId(),vb.definicionId());
            assertThrows(SecurityException.class,()->service.guardar(sa.swId(),va.id(),cve,"CWE-79","Prueba",Severidad.ALTA,"8.1",EstadoVulnerabilidad.MITIGADO,fecha));
            assertThrows(SecurityException.class,()->service.guardar(sa.swId(),va.id(),cve,"CWE-79","Cambio compartido",Severidad.ALTA,"8.1",EstadoVulnerabilidad.NO_MITIGADO,fecha));
            assertThrows(IllegalArgumentException.class,()->service.eliminar(sb.swId(),va.id()));
            Vulnerabilidad sin=service.guardar(a.swId(),0,"","","Sin score",null,"",EstadoVulnerabilidad.NO_MITIGADO,fecha);assertNull(sin.score());service.eliminar(a.swId(),sin.id());
            service.eliminar(a.swId(),va.id());assertTrue(repo.listar(a.swId()).isEmpty());assertEquals(1,repo.listar(b.swId()).size());
        }finally{for(Software sw:new Software[]{a,b})if(sw!=null){for(Vulnerabilidad v:repo.listar(sw.swId()))service.eliminar(sw.swId(),v.id());softwares.eliminar(sw.activoId(),sw.swId());}if(activo>0)inventario.eliminar(activo);if(definicion>0)try(Connection c=AppContext.getInstance().getDatabaseConfig().getConnection();PreparedStatement q=c.prepareStatement("DELETE dbo.Vulnerabilidad WHERE Id=? AND Cve=?")){q.setLong(1,definicion);q.setString(2,cve);q.executeUpdate();}}
    }

    @Test
    void registraRecuperaYRechazaIpDuplicada() throws Exception {
        String nombre = "prueba-integracion-" + UUID.randomUUID();
        String ip = "198.18.254.253";
        long id = -1;
        IInventarioService servicio = new InventarioService(new ActivoRepository(new DatabaseConfig()));
        try {
            Activo activo = servicio.registrar(nombre, ip, TipoActivo.SERVIDOR, "Validación automática áéñ", "AA:BB:CC:DD:EE:01", "SN-SQL", "Tecnología", "TI-001");
            id = activo.id();
            assertTrue(id > 0);
            // Otra instancia y otra conexión deben recuperar la fila persistida.
            assertTrue(new ActivoRepository(new DatabaseConfig()).listar().contains(activo));
            IllegalArgumentException duplicado = assertThrows(IllegalArgumentException.class,
                    () -> servicio.registrar(nombre, ip, TipoActivo.ROUTER, "Prueba"));
            assertEquals("La dirección IP ya está registrada.", duplicado.getMessage());
            Activo editado = servicio.editar(id, nombre, ip, TipoActivo.ROUTER, "Editado",
                    "AA:BB:CC:DD:EE:02", "SN-EDITADO", "Tecnología", "TI-001");
            assertTrue(new ActivoRepository(new DatabaseConfig()).listar().contains(editado));
            for (TipoActivo tipo : TipoActivo.values()) {
                Activo conTipo = servicio.editar(id, nombre, ip, tipo, "Prueba de tipos",
                        "", "", "", "");
                assertTrue(new ActivoRepository(new DatabaseConfig()).listar().contains(conTipo));
            }
            servicio.eliminar(id);
            assertFalse(servicio.listar().stream().anyMatch(a -> a.id() == editado.id()));
            assertThrows(SecurityException.class, () -> servicio.eliminar(editado.id()));
        } finally {
            if (id > 0) {
                try (Connection conexion = AppContext.getInstance().getDatabaseConfig().getConnection();
                     PreparedStatement borrar = conexion.prepareStatement(
                             "DELETE FROM dbo.Inventario WHERE Id = ? AND Hostname = ?")) {
                    borrar.setLong(1, id);
                    borrar.setNString(2, nombre);
                    borrar.executeUpdate();
                }
            }
        }
    }
}
