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

public final class ActivoRepository implements IActivoRepository {
    private final DatabaseConfig dbConfig;
    private static final String ACTIVOS = """
            SELECT i.Id, i.Hostname, i.DireccionIp, i.Tipo, i.Responsable, i.DireccionMac, i.Serial,
                   CASE WHEN ar.AreaId<>N'' THEN ar.NombreArea ELSE i.Area END AS Area,
                   COALESCE(ar.AreaId,i.AreaId) AS AreaId
            FROM dbo.Inventario i LEFT JOIN dbo.ActivoEmpresa a ON a.EquipoId=i.Id
            LEFT JOIN dbo.Area ar ON ar.AreaId=a.AreaId
            """;

    public ActivoRepository(DatabaseConfig dbConfig) {
        this.dbConfig = java.util.Objects.requireNonNull(dbConfig);
    }

    public List<Activo> listar() {
        Seguridad.cuenta();
        try (Connection c = dbConfig.getConnection(); PreparedStatement q = c.prepareStatement(ACTIVOS + " ORDER BY i.Id"); ResultSet r = q.executeQuery()) {
            List<Activo> lista = new ArrayList<>();
            while (r.next()) lista.add(leer(r));
            return List.copyOf(lista);
        } catch (SQLException | IllegalArgumentException ex) {
            throw fallo(ex);
        }
    }

    public Activo guardar(Activo a) {
        return escribir(a, false);
    }

    public Activo editar(Activo a) {
        return escribir(a, true);
    }

    private Activo escribir(Activo a, boolean editar) {
        Seguridad.rol(Rol.TECNICO);
        if (editar) Seguridad.activo(a.id());
        String escritura = editar ? "UPDATE dbo.Inventario SET Hostname=?, DireccionIp=?, Tipo=?, Responsable=?, DireccionMac=?, Serial=?, Area=@area, AreaId=@areaId OUTPUT INSERTED.Id INTO @ids WHERE Id=?" : "INSERT INTO dbo.Inventario (Hostname, DireccionIp, Tipo, Responsable, DireccionMac, Serial, Area, AreaId) OUTPUT INSERTED.Id INTO @ids VALUES (?, ?, ?, ?, ?, ?, @area, @areaId)";
        String sql = """
                SET NOCOUNT ON;
                DECLARE @ids TABLE (Id BIGINT);
                DECLARE @area NVARCHAR(150) = ?, @codigo NVARCHAR(50) = ?;
                DECLARE @areaId NVARCHAR(50) = dbo.AreaIdInventario(@codigo, @area);
                """ + escritura + "; " + ACTIVOS + " JOIN @ids ids ON ids.Id=i.Id";
        try (Connection c = dbConfig.getConnection(); PreparedStatement q = c.prepareStatement(sql)) {
            q.setNString(1, a.area());
            q.setNString(2, a.areaId());
            q.setNString(3, a.hostname());
            q.setString(4, a.direccionIp());
            q.setString(5, a.tipo().name());
            q.setNString(6, a.responsable());
            q.setString(7, a.direccionMac());
            q.setNString(8, a.serial());
            if (editar) q.setLong(9, a.id());
            try (ResultSet r = q.executeQuery()) {
                if (!r.next()) throw new IllegalArgumentException("El activo ya no existe. Actualiza el inventario.");
                Activo persistido = leer(r);
                Sql.auditar(c, Sesion.exigir().id(), editar ? "EDITAR" : "AGREGAR", "Activo", persistido.id(), a.hostname());
                return persistido;
            }
        } catch (SQLException ex) {
            if ((ex.getErrorCode() == 2601 || ex.getErrorCode() == 2627)
                    && ex.getMessage().contains("UQ_Inventario_DireccionIp_AreaId"))
                throw new IllegalArgumentException("La dirección IP ya está registrada en esa área.", ex);
            throw fallo(ex);
        }
    }

    private static Activo leer(ResultSet r) throws SQLException {
        return new Activo(r.getLong("Id"), r.getString("Hostname"), r.getString("DireccionIp"), TipoActivo.valueOf(r.getString("Tipo")), r.getString("Responsable"), r.getString("DireccionMac"), r.getString("Serial"), r.getString("Area"), r.getString("AreaId"));
    }

    public void eliminar(long id) {
        Seguridad.rol(Rol.TECNICO);
        Seguridad.activo(id);
        try (Connection c = dbConfig.getConnection(); PreparedStatement q = c.prepareStatement("DELETE FROM dbo.Inventario WHERE Id=?")) {
            q.setLong(1, id);
            if (q.executeUpdate() == 0)
                throw new IllegalArgumentException("El activo ya no existe. Actualiza el inventario.");
            Sql.auditar(c, Sesion.exigir().id(), "ELIMINAR", "Activo", id, "Registro eliminado");
        } catch (SQLException ex) {
            if (ex.getErrorCode() == 547)
                throw new IllegalArgumentException("No se puede eliminar el equipo porque tiene software o relaciones de catálogo asociados.", ex);
            throw fallo(ex);
        }
    }

    private PersistenciaException fallo(Exception ex) {
        return new PersistenciaException("No se pudo completar la operación en SQL Server. Comprueba la conexión, el esquema y los permisos.", ex);
    }
}
