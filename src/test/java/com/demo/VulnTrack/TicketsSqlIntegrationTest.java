package com.demo.VulnTrack;
import com.demo.VulnTrack.service.IVulnerabilidadService;
import com.demo.VulnTrack.service.ISoftwareService;
import com.demo.VulnTrack.service.IInventarioService;
import com.demo.VulnTrack.service.ITicketService;
import com.demo.VulnTrack.service.ICuentaService;
import com.demo.VulnTrack.config.AppContext;
import com.demo.VulnTrack.config.DatabaseConfig;
import com.demo.VulnTrack.repository.ActivoRepository;
import com.demo.VulnTrack.repository.SoftwareRepository;
import com.demo.VulnTrack.repository.Sql;
import com.demo.VulnTrack.repository.VulnerabilidadRepository;
import com.demo.VulnTrack.service.CuentaService;
import com.demo.VulnTrack.service.InventarioService;
import com.demo.VulnTrack.service.SoftwareService;
import com.demo.VulnTrack.service.TicketService;
import com.demo.VulnTrack.service.VulnerabilidadService;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.time.LocalDate;
import java.sql.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="VULNTRACK_SQL_INTEGRATION",matches="true")
class TicketsSqlIntegrationTest {
 private static Cuenta login(String usuario){return AppContext.getInstance().getAutenticacionService().entrar(usuario,(switch(usuario){case "tecnico"->"Tecnico.Prueba2026!";case "usuario"->"Usuario.Prueba2026!";default->"Especialista.Prueba2026!";}).toCharArray());}
 @AfterEach void salir(){Sesion.cerrar();}
 @Test void flujoCompletoConPermisosEvidenciasValidacionYReapertura()throws Exception{
  Cuenta tecnico=login("tecnico");long activo=0,aislado=0;
  try{
   IInventarioService inventario=new InventarioService(new ActivoRepository(new DatabaseConfig()));ISoftwareService sws=new SoftwareService(new SoftwareRepository(new DatabaseConfig()));VulnerabilidadRepository vr=new VulnerabilidadRepository(new DatabaseConfig());IVulnerabilidadService vs=new VulnerabilidadService(vr);ITicketService ts=AppContext.getInstance().getTicketService();
   activo=inventario.registrar("ticket-test-"+UUID.randomUUID(),"198.18.254.249",TipoActivo.SERVIDOR,"Prueba","","","Área sin cuentas asignadas","SIN-ALCANCE-"+UUID.randomUUID()).id();final long aid=activo;
   aislado=inventario.registrar("otra-area-test-"+UUID.randomUUID(),"198.18.254.248",TipoActivo.SERVIDOR,"Prueba").id();final long otroActivo=aislado;
   Software sw=sws.registrar(activo,CategoriaSoftware.OS,"Sistema de prueba","1","Activo"),otro=sws.registrar(activo,CategoriaSoftware.APLICACION,"Otro software","1","Activo");
   Vulnerabilidad v=vs.guardar(sw.swId(),0,"","CWE-79","Hallazgo del flujo",Severidad.ALTA,"8.1",EstadoVulnerabilidad.NO_MITIGADO,LocalDate.now());
   Vulnerabilidad sinTicket=vs.guardar(otro.swId(),0,"","","Sin ticket",null,"",EstadoVulnerabilidad.NO_MITIGADO,LocalDate.now());
   Software fueraArea=sws.registrar(aislado,CategoriaSoftware.OS,"Consulta global","1","Activo");
   Vulnerabilidad hallazgoFueraArea=vs.guardar(fueraArea.swId(),0,"","","Consulta global",null,"",EstadoVulnerabilidad.NO_MITIGADO,LocalDate.now());
   Cuenta especialista=ts.especialistas(v.id()).getFirst();long ticket=ts.crear(v.id(),especialista.id(),"Mitigar con evidencia inicial", "ALTA",LocalDate.now().plusDays(3));
   assertThrows(IllegalArgumentException.class,()->ts.crear(v.id(),especialista.id(),"Duplicado","ALTA",LocalDate.now().plusDays(3)));
   assertThrows(RuntimeException.class,()->ts.transicion(ticket,"VALIDAR","Sin informe",null));
   AppContext.getInstance().getCorreccionService().proponer(v.id(),"Revisar título y CWE");
   login("usuario");assertTrue(ts.listar().stream().anyMatch(t->t.id()==ticket));
   assertTrue(new ActivoRepository(new DatabaseConfig()).listar().stream().anyMatch(a->a.id()==otroActivo));
   assertTrue(new SoftwareRepository(new DatabaseConfig()).listarPorActivo(otroActivo).contains(fueraArea));
   assertTrue(vr.listar(fueraArea.swId()).contains(hallazgoFueraArea));
   assertFalse(ts.detalle(ticket).isBlank());
   assertThrows(SecurityException.class,()->new SoftwareRepository(new DatabaseConfig()).guardar(fueraArea));
   assertThrows(SecurityException.class,()->new SoftwareRepository(new DatabaseConfig()).editar(fueraArea));
   assertThrows(SecurityException.class,()->new SoftwareRepository(new DatabaseConfig()).eliminar(otroActivo,fueraArea.swId()));
   assertThrows(SecurityException.class,()->vr.guardar(hallazgoFueraArea));
   assertThrows(SecurityException.class,()->vr.editar(hallazgoFueraArea));
   assertThrows(SecurityException.class,()->vr.eliminar(fueraArea.swId(),hallazgoFueraArea.id()));
   try(Connection c=AppContext.getInstance().getDatabaseConfig().getConnection();PreparedStatement p=Sql.preparar(c,"SELECT COUNT(*) FROM dbo.Inventario WHERE Id=?",otroActivo);ResultSet r=p.executeQuery()){r.next();assertEquals(1,r.getInt(1));}
   assertThrows(SecurityException.class,()->inventario.eliminar(aid));
   assertThrows(SecurityException.class,()->ts.transicion(ticket,"ACEPTAR","No autorizado",null));
   assertThrows(SecurityException.class,()->AppContext.getInstance().getCuentaService().listar());
   login("especialista");assertTrue(ts.listar().stream().anyMatch(t->t.id()==ticket));
   assertThrows(SecurityException.class,()->new SoftwareRepository(new DatabaseConfig()).listarPorActivo(aid).stream().filter(s->s.swId()==otro.swId()).findFirst().orElseThrow(()->new SecurityException("Oculto")));
   assertThrows(SecurityException.class,()->vr.listar(otro.swId()));
   assertThrows(SecurityException.class,()->ts.transicion(ticket,"VALIDAR","No autorizado",null));
   ts.transicion(ticket,"ACEPTAR","Aceptado",null);assertThrows(SecurityException.class,()->ts.transicion(ticket,"ACEPTAR","Otra aceptación",null));
   InformeMitigacion informe=new InformeMitigacion("Actualización","Se aplicó el parche","1","2",LocalDate.now(),"Reprueba","No se reproduce","Sin riesgo residual identificado","Salida de verificación adjunta","prueba.txt","resultado correcto".getBytes(java.nio.charset.StandardCharsets.UTF_8));
   ts.presentar(ticket,informe);assertEquals(EstadoVulnerabilidad.NO_MITIGADO,vr.listar(sw.swId()).getFirst().estado());
   var propuesta=AppContext.getInstance().getCorreccionService().listar(v.id()).getFirst();vs.guardar(sw.swId(),v.id(),"","CWE-79","Hallazgo revisado",Severidad.ALTA,"8.1",EstadoVulnerabilidad.NO_MITIGADO,LocalDate.now());AppContext.getInstance().getCorreccionService().resolver(v.id(),propuesta.id(),"Título corregido");
   login("tecnico");assertTrue(ts.detalle(ticket).contains("Se aplicó el parche"));long adjunto=ts.adjuntos(ticket).keySet().iterator().next();assertArrayEquals(informe.archivo(),ts.descargar(ticket,adjunto));
   ts.transicion(ticket,"DEVOLVER","Añadir evidencia de comprobación",null);
   login("especialista");ts.presentar(ticket,informe);
   login("tecnico");ts.transicion(ticket,"VALIDAR","Comprobación independiente correcta",null);
   Vulnerabilidad mitigada=vr.listar(sw.swId()).getFirst();assertEquals(EstadoVulnerabilidad.MITIGADO,mitigada.estado());assertEquals("8.1",mitigada.score().toPlainString());
   assertThrows(RuntimeException.class,()->vr.eliminar(sw.swId(),v.id()));
   try(Connection c=AppContext.getInstance().getDatabaseConfig().getConnection();PreparedStatement p=Sql.preparar(c,"UPDATE dbo.Hallazgo SET Estado='NO_MITIGADO' WHERE Id=?",v.id())){assertThrows(SQLException.class,()->p.executeUpdate());}
   ts.transicion(ticket,"REABRIR","La prueba posterior vuelve a fallar",null);assertEquals(EstadoVulnerabilidad.NO_MITIGADO,vr.listar(sw.swId()).getFirst().estado());
   ts.transicion(ticket,"CANCELAR","Se reorganiza la atención",null);
   long segundo=ts.crear(v.id(),especialista.id(),"Nueva atención","MEDIA",LocalDate.now().plusDays(4));
   login("especialista");ts.transicion(segundo,"RECHAZAR","Requiere reasignación",null);
   login("tecnico");ts.transicion(segundo,"REASIGNAR","Nueva asignación confirmada",especialista.id());assertTrue(ts.listar().stream().anyMatch(t->t.id()==segundo&&t.estado().equals("PENDIENTE")));
   assertTrue(ts.detalle(ticket).contains("CERRADO"));
  }finally{login("tecnico");PruebasSql.limpiarActivo(activo,tecnico.id());PruebasSql.limpiarActivo(aislado,tecnico.id());}
 }
 @Test void gestionaCuentasReautenticaYExigeCambioDeClave()throws Exception{
  Cuenta tecnico=login("tecnico");ICuentaService s=AppContext.getInstance().getCuentaService();String usuario="prueba_"+UUID.randomUUID().toString().replace("-","");long id=0;
  try{
   assertThrows(SecurityException.class,()->s.guardar(0,usuario,"Prueba",usuario+"@vulntrack.test",Rol.USUARIO,true,false,"","TI-001","Temporal.Prueba2026!".toCharArray(),"incorrecta".toCharArray()));
   s.guardar(0,usuario,"Prueba",usuario+"@vulntrack.test",Rol.USUARIO,true,false,"","TI-001","Temporal.Prueba2026!".toCharArray(),"Tecnico.Prueba2026!".toCharArray());id=s.listar().stream().filter(c->c.usuario().equals(usuario)).findFirst().orElseThrow().id();
   Cuenta nueva=AppContext.getInstance().getAutenticacionService().entrar(usuario,"Temporal.Prueba2026!".toCharArray());assertTrue(nueva.cambiarClave());assertThrows(SecurityException.class,()->new ActivoRepository(new DatabaseConfig()).listar());
   AppContext.getInstance().getAutenticacionService().cambiarClave("Temporal.Prueba2026!".toCharArray(),"Nueva.Prueba2026!".toCharArray());assertFalse(Sesion.exigir().cambiarClave());
   login("tecnico");for(int n=0;n<5;n++)assertThrows(SecurityException.class,()->AppContext.getInstance().getAutenticacionService().entrar(usuario,"incorrecta".toCharArray()));
   assertThrows(SecurityException.class,()->AppContext.getInstance().getAutenticacionService().entrar(usuario,"Nueva.Prueba2026!".toCharArray()));
   login("tecnico");s.guardar(id,usuario,"Prueba",usuario+"@vulntrack.test",Rol.USUARIO,false,false,"","TI-001",new char[0],"Tecnico.Prueba2026!".toCharArray());assertThrows(SecurityException.class,()->AppContext.getInstance().getAutenticacionService().entrar(usuario,"Nueva.Prueba2026!".toCharArray()));
  }finally{login("tecnico");PruebasSql.limpiarCuenta(id);}
 }
}
