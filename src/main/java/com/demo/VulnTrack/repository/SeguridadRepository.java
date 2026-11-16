package com.demo.VulnTrack.repository;
import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.Rol;
import com.demo.VulnTrack.Sesion;

import com.demo.VulnTrack.config.DatabaseConfig;
import java.sql.*;
public final class SeguridadRepository {
 private final DatabaseConfig dbConfig;
 public SeguridadRepository(DatabaseConfig dbConfig){this.dbConfig=java.util.Objects.requireNonNull(dbConfig);}
 public Cuenta cuenta(){Cuenta sesion=Sesion.exigir();try(Connection c=dbConfig.getConnection();PreparedStatement p=Sql.preparar(c,"SELECT * FROM dbo.Cuenta WHERE Id=? AND Activa=1",sesion.id());ResultSet r=p.executeQuery()){
  if(!r.next())throw new SecurityException("La cuenta está desactivada.");Cuenta actual=AutenticacionRepository.leer(r);
  if(actual.rol()!=sesion.rol()||actual.administraCuentas()!=sesion.administraCuentas()||actual.cambiarClave())throw new SecurityException("Los permisos cambiaron. Inicia sesión de nuevo.");return actual;
 }catch(SQLException ex){throw Sql.fallo(ex);}}
 public void rol(Rol... roles){Cuenta c=cuenta();for(Rol r:roles)if(c.rol()==r)return;throw new SecurityException("Tu rol no permite esta operación.");}
 public boolean es(Rol... roles){Cuenta c=Sesion.actual();if(c==null)return false;for(Rol r:roles)if(c.rol()==r)return true;return false;}
 public void activo(long id) {
  exigirRegistro("SELECT 1 FROM dbo.Inventario WHERE Id=?", id, "No tienes acceso al activo.");
 }

 public void software(long id) {
  exigirRegistro("""
   SELECT 1 FROM dbo.Software s
   JOIN dbo.Inventario a ON a.Id=s.ActivoId
   WHERE s.SwId=?
   """, id, "No tienes acceso al software.");
 }

 public void hallazgo(long id) {
  exigirRegistro("""
   SELECT 1 FROM dbo.Hallazgo h
   JOIN dbo.Software s ON s.SwId=h.SwId
   JOIN dbo.Inventario a ON a.Id=s.ActivoId
   WHERE h.Id=?
   """, id, "No tienes acceso al hallazgo.");
 }

 private void exigirRegistro(String consulta, long id, String mensaje) {
  cuenta();
  try (Connection db = dbConfig.getConnection();
       PreparedStatement p = Sql.preparar(db, consulta, id);
       ResultSet r = p.executeQuery()) {
   if (!r.next()) throw new SecurityException(mensaje);
  } catch (SQLException ex) {
   throw Sql.fallo(ex);
  }
 }
}
