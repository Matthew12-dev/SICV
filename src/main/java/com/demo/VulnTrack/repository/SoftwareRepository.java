package com.demo.VulnTrack.repository;

import com.demo.VulnTrack.Activo;
import com.demo.VulnTrack.CategoriaSoftware;
import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.PersistenciaException;
import com.demo.VulnTrack.Rol;
import com.demo.VulnTrack.Seguridad;
import com.demo.VulnTrack.Sesion;
import com.demo.VulnTrack.Software;
import com.demo.VulnTrack.Ticket;

import com.demo.VulnTrack.config.DatabaseConfig;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public final class SoftwareRepository implements ISoftwareRepository {
    private final DatabaseConfig dbConfig;

    public SoftwareRepository(DatabaseConfig dbConfig) {
        this.dbConfig = java.util.Objects.requireNonNull(dbConfig);
    }

    @Override
    public List<Software> listarPorActivo(long activoId) {
        Seguridad.activo(activoId);
        Cuenta usuario = Seguridad.cuenta();
        try (Connection c = dbConfig.getConnection(); PreparedStatement q = c.prepareStatement("SELECT ActivoId, SwId, Categoria, Nombre, Version, Estado FROM dbo.Software WHERE ActivoId=? AND (?<>'ESPECIALISTA' OR EXISTS(SELECT 1 FROM dbo.Ticket t JOIN dbo.Hallazgo h ON h.Id=t.HallazgoId JOIN dbo.TicketEspecialista x ON x.TicketId=t.Id WHERE h.SwId=dbo.Software.SwId AND x.EspecialistaId=?)) ORDER BY SwId")) {
            q.setLong(1, activoId);
            q.setString(2, usuario.rol().name());
            q.setLong(3, usuario.id());
            try (ResultSet r = q.executeQuery()) {
                List<Software> lista = new ArrayList<>();
                while (r.next())
                    lista.add(new Software(r.getLong("ActivoId"), r.getLong("SwId"), CategoriaSoftware.valueOf(r.getString("Categoria")), r.getString("Nombre"), r.getString("Version"), r.getString("Estado")));
                return List.copyOf(lista);
            }
        } catch (SQLException ex) {
            throw new PersistenciaException("No se pudo consultar las instalaciones del activo. Pulsa Actualizar para reintentar.", ex);
        }
    }

    @Override
    public Software guardar(Software s) {
        return escribir(s, false);
    }

    @Override
    public Software editar(Software s) {
        return escribir(s, true);
    }

    private Software escribir(Software s, boolean editar) {
        Seguridad.rol(Rol.TECNICO);
        Seguridad.activo(s.activoId());
        if (editar) Seguridad.software(s.swId());
        String escritura = editar ? "UPDATE dbo.Software SET Categoria=?, Nombre=?, Version=?, Estado=? OUTPUT INSERTED.SwId INTO @ids WHERE ActivoId=? AND SwId=?" : "INSERT dbo.Software(Categoria, Nombre, Version, Estado, ActivoId) OUTPUT INSERTED.SwId INTO @ids VALUES(?, ?, ?, ?, ?)";
        String sql = "SET NOCOUNT ON; DECLARE @ids TABLE (Id BIGINT); " + escritura + "; SELECT Id FROM @ids";
        try (Connection c = dbConfig.getConnection(); PreparedStatement q = c.prepareStatement(sql)) {
            q.setString(1, s.categoria().name());
            q.setNString(2, s.nombre());
            q.setNString(3, s.version());
            q.setNString(4, s.estado());
            q.setLong(5, s.activoId());
            if (editar) q.setLong(6, s.swId());
            try (ResultSet r = q.executeQuery()) {
                if (!r.next())
                    throw new IllegalArgumentException("El software ya no existe en este activo. Actualiza la vista.");
                Sql.auditar(c, Sesion.exigir().id(), editar ? "EDITAR" : "AGREGAR", "Software", r.getLong(1), s.nombre());
                return new Software(s.activoId(), r.getLong(1), s.categoria(), s.nombre(), s.version(), s.estado());
            }
        } catch (SQLException ex) {
            if (ex.getErrorCode() == 547)
                throw new IllegalArgumentException("El activo ya no existe o la categoría no es válida. Actualiza el inventario.", ex);
            throw new PersistenciaException("No se pudo guardar el software. Comprueba la conexión y los permisos.", ex);
        }
    }

    @Override
    public void eliminar(long activoId, long swId) {
        Seguridad.rol(Rol.TECNICO);
        Seguridad.activo(activoId);
        Seguridad.software(swId);
        try (Connection c = dbConfig.getConnection(); PreparedStatement q = c.prepareStatement("DELETE dbo.Software WHERE ActivoId=? AND SwId=?")) {
            q.setLong(1, activoId);
            q.setLong(2, swId);
            if (q.executeUpdate() != 1)
                throw new IllegalArgumentException("El software ya no existe en este activo. Actualiza la vista.");
            Sql.auditar(c, Sesion.exigir().id(), "ELIMINAR", "Software", swId, "Activo " + activoId);
        } catch (SQLException ex) {
            if (ex.getErrorCode() == 547)
                throw new IllegalArgumentException("No se puede eliminar el software porque tiene vulnerabilidades asociadas.", ex);
            throw new PersistenciaException("No se pudo eliminar el software. Comprueba la conexión y los permisos.", ex);
        }
    }
}
