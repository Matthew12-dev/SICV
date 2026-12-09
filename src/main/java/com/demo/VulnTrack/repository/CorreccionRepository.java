package com.demo.VulnTrack.repository;

import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.Rol;
import com.demo.VulnTrack.Seguridad;
import com.demo.VulnTrack.Sesion;

import com.demo.VulnTrack.config.DatabaseConfig;
import com.demo.VulnTrack.service.CorreccionService.Propuesta;

import java.sql.*;
import java.util.*;

public final class CorreccionRepository implements ICorreccionRepository {
    private final DatabaseConfig dbConfig;

    public CorreccionRepository(DatabaseConfig dbConfig) {
        this.dbConfig = java.util.Objects.requireNonNull(dbConfig);
    }

    public void proponer(long hallazgo, String texto) {
        Seguridad.rol(Rol.TECNICO);
        Seguridad.hallazgo(hallazgo);
        TicketRepository.texto(texto, 2000, "Propuesta");
        try (Connection c = dbConfig.getConnection()) {
            long id = Sql.id(c, "INSERT dbo.Correccion(HallazgoId,TecnicoId,Propuesta) OUTPUT INSERTED.Id VALUES(?,?,?)", hallazgo, Sesion.exigir().id(), texto);
            Sql.auditar(c, Sesion.exigir().id(), "PROPUESTA_CORRECCION", "Correccion", id, texto);
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public List<Propuesta> listar(long hallazgo) {
        Seguridad.rol(Rol.ESPECIALISTA);
        Seguridad.hallazgo(hallazgo);
        try (Connection c = dbConfig.getConnection(); PreparedStatement p = Sql.preparar(c, "SELECT p.*,c.Nombre FROM dbo.Correccion p JOIN dbo.Cuenta c ON c.Id=p.TecnicoId WHERE HallazgoId=? ORDER BY p.Id", hallazgo); ResultSet r = p.executeQuery()) {
            List<Propuesta> l = new ArrayList<>();
            while (r.next())
                l.add(new Propuesta(r.getLong("Id"), r.getString("Nombre"), r.getString("Propuesta"), r.getString("Resolucion")));
            return l;
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public void resolver(long hallazgo, long id, String resolucion) {
        Seguridad.rol(Rol.ESPECIALISTA);
        Seguridad.hallazgo(hallazgo);
        TicketRepository.texto(resolucion, 2000, "Resolución");
        try (Connection c = dbConfig.getConnection()) {
            if (Sql.ejecutar(c, "UPDATE dbo.Correccion SET Resolucion=?,RevisorId=? WHERE Id=? AND HallazgoId=? AND Resolucion IS NULL", resolucion, Sesion.exigir().id(), id, hallazgo) != 1)
                throw new IllegalArgumentException("La propuesta ya fue revisada.");
            Sql.auditar(c, Sesion.exigir().id(), "REVISION_CORRECCION", "Correccion", id, resolucion);
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }
}
