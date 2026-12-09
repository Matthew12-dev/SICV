package com.demo.VulnTrack.repository;

import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.Rol;
import com.demo.VulnTrack.Sesion;

import com.demo.VulnTrack.config.DatabaseConfig;

import java.sql.*;

public final class SeguridadRepository {
    private final DatabaseConfig dbConfig;

    public SeguridadRepository(DatabaseConfig dbConfig) {
        this.dbConfig = java.util.Objects.requireNonNull(dbConfig);
    }

    public Cuenta cuenta() {
        Cuenta sesion = Sesion.exigir();
        try (Connection c = dbConfig.getConnection(); PreparedStatement p = Sql.preparar(c, "SELECT * FROM dbo.Cuenta WHERE Id=? AND Activa=1", sesion.id()); ResultSet r = p.executeQuery()) {
            if (!r.next()) throw new SecurityException("La cuenta está desactivada.");
            Cuenta actual = AutenticacionRepository.leer(r);
            if (actual.rol() != sesion.rol() || actual.administraCuentas() != sesion.administraCuentas() || actual.cambiarClave())
                throw new SecurityException("Los permisos cambiaron. Inicia sesión de nuevo.");
            return actual;
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public void rol(Rol... roles) {
        Cuenta c = cuenta();
        for (Rol r : roles) if (c.rol() == r) return;
        throw new SecurityException("Tu rol no permite esta operación.");
    }

    public boolean es(Rol... roles) {
        Cuenta c = Sesion.actual();
        if (c == null) return false;
        for (Rol r : roles) if (c.rol() == r) return true;
        return false;
    }

    public void activo(long id) {
        cuenta();
        try (Connection db = dbConfig.getConnection(); PreparedStatement p = Sql.preparar(db, "SELECT 1 FROM dbo.Inventario WHERE Id=?", id); ResultSet r = p.executeQuery()) {
            if (!r.next()) throw new SecurityException("No tienes acceso al activo.");
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public void software(long id) {
        Cuenta c = cuenta();
        try (Connection db = dbConfig.getConnection(); PreparedStatement p = Sql.preparar(db, "SELECT 1 FROM dbo.Software s JOIN dbo.Inventario a ON a.Id=s.ActivoId WHERE s.SwId=? AND (?<>'ESPECIALISTA' OR EXISTS(SELECT 1 FROM dbo.Ticket t JOIN dbo.Hallazgo h ON h.Id=t.HallazgoId JOIN dbo.TicketEspecialista x ON x.TicketId=t.Id WHERE h.SwId=s.SwId AND x.EspecialistaId=?))", id, c.rol().name(), c.id()); ResultSet r = p.executeQuery()) {
            if (!r.next()) throw new SecurityException("No tienes acceso al software.");
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public void hallazgo(long id) {
        Cuenta c = cuenta();
        try (Connection db = dbConfig.getConnection(); PreparedStatement p = Sql.preparar(db, "SELECT h.SwId FROM dbo.Hallazgo h WHERE h.Id=? AND (?<>'ESPECIALISTA' OR EXISTS(SELECT 1 FROM dbo.Ticket t JOIN dbo.TicketEspecialista x ON x.TicketId=t.Id WHERE t.HallazgoId=h.Id AND x.EspecialistaId=?))", id, c.rol().name(), c.id()); ResultSet r = p.executeQuery()) {
            if (!r.next()) throw new SecurityException("No tienes acceso al hallazgo.");
            software(r.getLong(1));
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }
}
