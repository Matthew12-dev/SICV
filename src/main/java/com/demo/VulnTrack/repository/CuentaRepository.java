package com.demo.VulnTrack.repository;

import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.PasswordHash;
import com.demo.VulnTrack.Rol;
import com.demo.VulnTrack.Seguridad;
import com.demo.VulnTrack.Ticket;

import com.demo.VulnTrack.config.DatabaseConfig;

import java.sql.*;
import java.util.*;

public final class CuentaRepository implements ICuentaRepository {
    private final DatabaseConfig dbConfig;

    public CuentaRepository(DatabaseConfig dbConfig) {
        this.dbConfig = java.util.Objects.requireNonNull(dbConfig);
    }

    private Cuenta admin() {
        Cuenta u = Seguridad.cuenta();
        if (!u.administraCuentas()) throw new SecurityException("Se requiere el permiso de gestión de cuentas.");
        return u;
    }

    public List<Cuenta> listar() {
        admin();
        try (Connection c = dbConfig.getConnection(); PreparedStatement p = Sql.preparar(c, "SELECT * FROM dbo.Cuenta ORDER BY Nombre"); ResultSet r = p.executeQuery()) {
            List<Cuenta> l = new ArrayList<>();
            while (r.next()) l.add(AutenticacionRepository.leer(r));
            return l;
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public boolean activa(long id) {
        admin();
        try (Connection c = dbConfig.getConnection(); PreparedStatement p = Sql.preparar(c, "SELECT Activa FROM dbo.Cuenta WHERE Id=?", id); ResultSet r = p.executeQuery()) {
            return r.next() && r.getBoolean(1);
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        }
    }

    public void guardar(long id, String usuario, String nombre, String correo, Rol rol, boolean activa, boolean gestiona, String especialidad, String areasHistoricasIgnoradas, char[] nueva, char[] claveAdmin) {
        Cuenta actor = admin();
        TicketRepository.texto(nombre, 150, "Nombre");
        TicketRepository.texto(correo, 200, "Correo");
        if (usuario == null || !usuario.matches("[a-zA-Z0-9_.-]{3,80}") || !correo.matches("[^@\\s]+@[^@\\s]+") || rol == null)
            throw new IllegalArgumentException("Revisa usuario, correo y rol.");
        if (especialidad == null || especialidad.length() > 150)
            throw new IllegalArgumentException("Especialidad admite hasta 150 caracteres.");
        String hash = (id == 0 || nueva.length > 0) ? PasswordHash.crear(nueva) : null;
        try (Connection c = dbConfig.getConnection()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement p = Sql.preparar(c, "SELECT PasswordHash FROM dbo.Cuenta WITH(UPDLOCK,HOLDLOCK) WHERE Id=? AND AdministraCuentas=1 AND Activa=1", actor.id()); ResultSet r = p.executeQuery()) {
                    if (!r.next() || !PasswordHash.verificar(claveAdmin, r.getString(1)))
                        throw new SecurityException("Reautenticación incorrecta.");
                }
                if (id == actor.id() && (!activa || !gestiona || rol != actor.rol()))
                    throw new IllegalArgumentException("No puedes desactivar ni retirar tus propios permisos desde esta sesión.");
                if (id > 0) {
                    try (PreparedStatement p = Sql.preparar(c, "SELECT COUNT(*) FROM dbo.Ticket t JOIN dbo.TicketEspecialista x ON x.TicketId=t.Id WHERE x.EspecialistaId=? AND t.Estado IN('PENDIENTE','EN_ATENCION','PENDIENTE_VALIDACION')", id); ResultSet r = p.executeQuery()) {
                        r.next();
                        if (r.getInt(1) > 0 && (!activa || rol != Rol.ESPECIALISTA))
                            throw new IllegalArgumentException("Retira al especialista de los equipos de atención activos o reasigna sus tickets antes de cambiar su cuenta.");
                    }
                    try (PreparedStatement p = Sql.preparar(c, "SELECT Rol FROM dbo.Cuenta WHERE Id=? AND EXISTS(SELECT 1 FROM dbo.Ticket WHERE TecnicoId=? AND Estado IN('PENDIENTE','EN_ATENCION','PENDIENTE_VALIDACION'))", id, id); ResultSet r = p.executeQuery()) {
                        if (r.next() && (!activa || !r.getString(1).equals(rol.name())))
                            throw new IllegalArgumentException("La cuenta tiene tickets activos. Deben resolverse o reasignarse antes de desactivarla o cambiar su rol.");
                    }
                    Sql.ejecutar(c, "UPDATE dbo.Cuenta SET Usuario=?,Nombre=?,Correo=?,Rol=?,Activa=?,AdministraCuentas=?,Especialidad=? WHERE Id=?", usuario.toLowerCase(Locale.ROOT), nombre, correo.toLowerCase(Locale.ROOT), rol.name(), activa, gestiona, especialidad, id);
                    if (hash != null)
                        Sql.ejecutar(c, "UPDATE dbo.Cuenta SET PasswordHash=?,CambiarClave=1,Intentos=0,BloqueadoHasta=NULL WHERE Id=?", hash, id);
                } else
                    id = Sql.id(c, "INSERT dbo.Cuenta(Usuario,Nombre,Correo,Rol,Activa,AdministraCuentas,Especialidad,PasswordHash,CambiarClave) OUTPUT INSERTED.Id VALUES(?,?,?,?,?,?,?,?,1)", usuario.toLowerCase(Locale.ROOT), nombre, correo.toLowerCase(Locale.ROOT), rol.name(), activa, gestiona, especialidad, hash);
                Sql.auditar(c, actor.id(), "GESTION_CUENTA", "Cuenta", id, "Rol=" + rol + "; activa=" + activa + "; permisos independientes del área" + (hash == null ? "" : "; restablecimiento de contraseña"));
                c.commit();
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        } finally {
            Arrays.fill(nueva, '\0');
            Arrays.fill(claveAdmin, '\0');
        }
    }
}
