package com.demo.VulnTrack.repository;

import com.demo.VulnTrack.CredencialesPrueba;
import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.PasswordHash;
import com.demo.VulnTrack.Rol;
import com.demo.VulnTrack.Sesion;

import com.demo.VulnTrack.config.DatabaseConfig;

import java.sql.*;
import java.util.*;
import java.time.*;

public final class AutenticacionRepository implements IAutenticacionRepository {
    private final DatabaseConfig dbConfig;

    public AutenticacionRepository(DatabaseConfig dbConfig) {
        this.dbConfig = java.util.Objects.requireNonNull(dbConfig);
    }

    public Cuenta entrar(String identificador, char[] clave) {
        String login = identificador == null ? "" : identificador.strip().toLowerCase(Locale.ROOT);
        try (Connection c = dbConfig.getConnection()) {
            c.setAutoCommit(false);
            try (PreparedStatement p = Sql.preparar(c, "SELECT * FROM dbo.Cuenta WITH(UPDLOCK,HOLDLOCK) WHERE Usuario=? OR Correo=?", login, login); ResultSet r = p.executeQuery()) {
                if (!r.next()) {
                    PasswordHash.verificar(clave, CredencialesPrueba.HASHES.get("fernando.racchumi.v"));
                    Sql.auditar(c, 0, "LOGIN_FALLIDO", "Cuenta", 0, "Credenciales incorrectas");
                    c.commit();
                    throw new SecurityException("Credenciales incorrectas o cuenta temporalmente bloqueada.");
                }
                long id = r.getLong("Id");
                Timestamp bloqueo = r.getTimestamp("BloqueadoHasta");
                if (!r.getBoolean("Activa") || (bloqueo != null && bloqueo.toInstant().isAfter(Instant.now()))) {
                    c.commit();
                    throw new SecurityException("Credenciales incorrectas o cuenta temporalmente bloqueada.");
                }
                if (!PasswordHash.verificar(clave, r.getString("PasswordHash"))) {
                    int intentos = r.getInt("Intentos") + 1;
                    Sql.ejecutar(c, "UPDATE dbo.Cuenta SET Intentos=?,BloqueadoHasta=? WHERE Id=?", intentos >= 5 ? 0 : intentos, intentos >= 5 ? Timestamp.from(Instant.now().plusSeconds(300)) : null, id);
                    Sql.auditar(c, id, "LOGIN_FALLIDO", "Cuenta", id, "Credenciales incorrectas");
                    c.commit();
                    throw new SecurityException("Credenciales incorrectas o cuenta temporalmente bloqueada.");
                }
                Cuenta cuenta = leer(r);
                Sql.ejecutar(c, "UPDATE dbo.Cuenta SET Intentos=0,BloqueadoHasta=NULL WHERE Id=?", id);
                Sql.auditar(c, id, "LOGIN", "Cuenta", id, "Inicio de sesión");
                c.commit();
                Sesion.iniciar(cuenta);
                return cuenta;
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        } finally {
            Arrays.fill(clave, '\0');
        }
    }

    public static Cuenta leer(ResultSet r) throws SQLException {
        return new Cuenta(r.getLong("Id"), r.getString("Usuario"), r.getString("Nombre"), r.getString("Correo"), Rol.valueOf(r.getString("Rol")), r.getBoolean("AdministraCuentas"), r.getBoolean("CambiarClave"), r.getString("Especialidad"));
    }

    public void salir() {
        Cuenta actual = Sesion.actual();
        Sesion.cerrar();
        if (actual != null) try (Connection c = dbConfig.getConnection()) {
            Sql.auditar(c, actual.id(), "LOGOUT", "Cuenta", actual.id(), "Cierre de sesión");
        } catch (SQLException ignored) {
        }
    }

    public void cambiarClave(char[] anterior, char[] nueva) {
        Cuenta actual = Sesion.exigir();
        String hash = PasswordHash.crear(nueva);
        try (Connection c = dbConfig.getConnection()) {
            c.setAutoCommit(false);
            try (PreparedStatement p = Sql.preparar(c, "SELECT PasswordHash FROM dbo.Cuenta WITH(UPDLOCK) WHERE Id=? AND Activa=1", actual.id()); ResultSet r = p.executeQuery()) {
                if (!r.next() || !PasswordHash.verificar(anterior, r.getString(1)))
                    throw new SecurityException("Contraseña actual incorrecta.");
                Sql.ejecutar(c, "UPDATE dbo.Cuenta SET PasswordHash=?,CambiarClave=0 WHERE Id=?", hash, actual.id());
                Sql.auditar(c, actual.id(), "CAMBIO_CLAVE", "Cuenta", actual.id(), "Cambio de contraseña");
                c.commit();
                Sesion.iniciar(new Cuenta(actual.id(), actual.usuario(), actual.nombre(), actual.correo(), actual.rol(), actual.administraCuentas(), false, actual.especialidad()));
            } catch (SQLException | RuntimeException ex) {
                c.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw Sql.fallo(ex);
        } finally {
            Arrays.fill(anterior, '\0');
            Arrays.fill(nueva, '\0');
        }
    }
}
