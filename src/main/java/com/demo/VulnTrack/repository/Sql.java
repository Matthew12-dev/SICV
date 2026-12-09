package com.demo.VulnTrack.repository;

import com.demo.VulnTrack.PersistenciaException;


import java.sql.*;
import java.util.*;

public final class Sql {
    private Sql() {
    }

    public static PreparedStatement preparar(Connection c, String sql, Object... args) throws SQLException {
        PreparedStatement p = c.prepareStatement(sql);
        for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
        return p;
    }

    public static int ejecutar(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement p = preparar(c, sql, args)) {
            return p.executeUpdate();
        }
    }

    public static long id(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement p = preparar(c, sql, args); ResultSet r = p.executeQuery()) {
            if (!r.next()) throw new IllegalArgumentException("El registro ya no existe.");
            return r.getLong(1);
        }
    }

    public static void auditar(Connection c, long actor, String accion, String entidad, long id, String detalle) throws SQLException {
        ejecutar(c, "INSERT dbo.Auditoria(CuentaId,Accion,Entidad,RegistroId,Detalle) VALUES(?,?,?,?,?)", actor == 0 ? null : actor, accion, entidad, id, detalle);
    }

    public static RuntimeException fallo(SQLException ex) {
        if (ex.getErrorCode() == 2601 || ex.getErrorCode() == 2627)
            return new IllegalArgumentException("Ya existe un registro equivalente o un ticket activo.", ex);
        return new PersistenciaException("No se pudo completar la operación en SQL Server.", ex);
    }
}
