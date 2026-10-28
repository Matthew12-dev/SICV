package com.demo.demotest;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public final class ActivoRepositorySqlServer implements ActivoRepository {
    @Override
    public List<Activo> listar() {
        try (Connection conexion = ConexionSql.abrir();
             PreparedStatement consulta = conexion.prepareStatement(
                     "SELECT Id, Hostname, DireccionIp, Tipo, Responsable FROM dbo.Inventario ORDER BY Id");
             ResultSet filas = consulta.executeQuery()) {
            List<Activo> activos = new ArrayList<>();
            while (filas.next()) activos.add(leer(filas));
            return List.copyOf(activos);
        } catch (SQLException | IllegalArgumentException ex) {
            throw new PersistenciaException("No se pudo consultar el inventario en SQL Server. Comprueba la conexión y la tabla Inventario.", ex);
        }
    }

    @Override
    public Activo guardar(String hostname, String ip, TipoActivo tipo, String responsable) {
        try (Connection conexion = ConexionSql.abrir();
             PreparedStatement consulta = conexion.prepareStatement("""
                     INSERT INTO dbo.Inventario (Hostname, DireccionIp, Tipo, Responsable)
                     OUTPUT INSERTED.Id
                     VALUES (?, ?, ?, ?)
                     """)) {
            consulta.setNString(1, hostname);
            consulta.setString(2, ip);
            consulta.setString(3, tipo.name());
            consulta.setNString(4, responsable);
            try (ResultSet resultado = consulta.executeQuery()) {
                if (!resultado.next()) throw new SQLException("SQL Server no devolvió el ID.");
                return new Activo(resultado.getLong(1), hostname, ip, tipo, responsable);
            }
        } catch (SQLException ex) {
            if (ex.getErrorCode() == 2601 || ex.getErrorCode() == 2627) {
                throw new IllegalArgumentException("La dirección IP ya está registrada.", ex);
            }
            throw new PersistenciaException("No se pudo guardar el activo en SQL Server. Comprueba la conexión antes de reintentar.", ex);
        }
    }

    private Activo leer(ResultSet fila) throws SQLException {
        return new Activo(fila.getLong("Id"), fila.getString("Hostname"),
                fila.getString("DireccionIp"), TipoActivo.valueOf(fila.getString("Tipo")),
                fila.getString("Responsable"));
    }
}
