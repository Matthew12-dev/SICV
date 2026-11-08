package com.demo.VulnTrack.repository;
import com.demo.VulnTrack.Activo;
import com.demo.VulnTrack.PersistenciaException;
import com.demo.VulnTrack.Rol;
import com.demo.VulnTrack.Seguridad;
import com.demo.VulnTrack.Sesion;
import com.demo.VulnTrack.TipoActivo;

import com.demo.VulnTrack.config.DatabaseConfig;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public final class ActivoRepository implements IActivoRepository, AutoCloseable {
 private final DatabaseConfig dbConfig;
 public ActivoRepository(DatabaseConfig dbConfig){this.dbConfig=java.util.Objects.requireNonNull(dbConfig);}
 @Override public void close(){dbConfig.close();}
    public List<Activo> listar() {
        Seguridad.cuenta();
        try (Connection c = dbConfig.getConnection();
             PreparedStatement q = c.prepareStatement("SELECT Id, Hostname, DireccionIp, Tipo, Responsable, DireccionMac, Serial, Area, AreaId FROM dbo.Inventario ORDER BY Id");
             ResultSet r = q.executeQuery()) {
            List<Activo> lista = new ArrayList<>();
            while (r.next()) lista.add(new Activo(r.getLong("Id"), r.getString("Hostname"), r.getString("DireccionIp"),
                    TipoActivo.valueOf(r.getString("Tipo")), r.getString("Responsable"), r.getString("DireccionMac"),
                    r.getString("Serial"), r.getString("Area"), r.getString("AreaId")));
            return List.copyOf(lista);
        } catch (SQLException | IllegalArgumentException ex) { throw fallo(ex); }
    }
    public Activo guardar(Activo a) { return escribir(a, false); }
    public Activo editar(Activo a) { return escribir(a, true); }
    private Activo escribir(Activo a, boolean editar) {
        Seguridad.rol(Rol.TECNICO);
        if (editar) Seguridad.activo(a.id());
        String sql = editar
                ? "UPDATE dbo.Inventario SET Hostname=?, DireccionIp=?, Tipo=?, Responsable=?, DireccionMac=?, Serial=?, Area=?, AreaId=? OUTPUT INSERTED.Id WHERE Id=?"
                : "INSERT INTO dbo.Inventario (Hostname, DireccionIp, Tipo, Responsable, DireccionMac, Serial, Area, AreaId) OUTPUT INSERTED.Id VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection c = dbConfig.getConnection(); PreparedStatement q = c.prepareStatement(sql)) {
            q.setNString(1, a.hostname()); q.setString(2, a.direccionIp()); q.setString(3, a.tipo().name());
            q.setNString(4, a.responsable()); q.setString(5, a.direccionMac()); q.setNString(6, a.serial());
            q.setNString(7, a.area()); q.setNString(8, a.areaId());
            if (editar) q.setLong(9, a.id());
            try (ResultSet r = q.executeQuery()) {
                if (!r.next()) throw new IllegalArgumentException("El activo ya no existe. Actualiza el inventario.");
                Sql.auditar(c,Sesion.exigir().id(),editar?"EDITAR":"AGREGAR","Activo",r.getLong(1),a.hostname());
                return new Activo(r.getLong(1), a.hostname(), a.direccionIp(), a.tipo(), a.responsable(),
                        a.direccionMac(), a.serial(), a.area(), a.areaId());
            }
        } catch (SQLException ex) {
            if (ex.getErrorCode() == 2601 || ex.getErrorCode() == 2627)
                throw new IllegalArgumentException("La dirección IP ya está registrada.", ex);
            throw fallo(ex);
        }
    }
    public void eliminar(long id) {
        Seguridad.rol(Rol.TECNICO); Seguridad.activo(id);
        try (Connection c = dbConfig.getConnection(); PreparedStatement q = c.prepareStatement("DELETE FROM dbo.Inventario WHERE Id=?")) {
            q.setLong(1, id);
            if (q.executeUpdate() == 0) throw new IllegalArgumentException("El activo ya no existe. Actualiza el inventario.");
            Sql.auditar(c,Sesion.exigir().id(),"ELIMINAR","Activo",id,"Registro eliminado");
        } catch (SQLException ex) {
            if (ex.getErrorCode() == 547)
                throw new IllegalArgumentException("No se puede eliminar el activo porque tiene softwares asociados.", ex);
            throw fallo(ex);
        }
    }
    private PersistenciaException fallo(Exception ex) {
        return new PersistenciaException("No se pudo completar la operación en SQL Server. Comprueba la conexión, el esquema y los permisos.", ex);
    }
}
