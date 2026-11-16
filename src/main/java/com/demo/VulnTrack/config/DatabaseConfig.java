package com.demo.VulnTrack.config;

import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.Sesion;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public class DatabaseConfig implements AutoCloseable {
    private static final String URL = "jdbc:sqlserver://127.0.0.1:14330;databaseName=VULNTRACK_ITERACION5;"
                + "encrypt=true;trustServerCertificate=true;"
                + "loginTimeout=5;socketTimeout=15000;applicationName=VulnTrack";

    public Connection getConnection() throws SQLException {
        Properties local = new Properties();
        Path archivo = Path.of("db.local.properties");
        if (Files.exists(archivo)) {
            try (InputStream entrada = Files.newInputStream(archivo)) {
                local.load(entrada);
            } catch (IOException ex) {
                throw new SQLException("No se pudo leer db.local.properties.", ex);
            }
        }
        String url = System.getenv().getOrDefault("VULNTRACK_SQL_URL",
                local.getProperty("url", URL));
        String usuario = System.getenv().getOrDefault("VULNTRACK_SQL_USER", local.getProperty("user", ""));
        if (usuario != null && !usuario.isBlank()) {
            Connection conexion = DriverManager.getConnection(url, usuario,
                    System.getenv().getOrDefault("VULNTRACK_SQL_PASSWORD", local.getProperty("password", "")));
            try (java.sql.PreparedStatement contexto = conexion.prepareStatement("EXEC sys.sp_set_session_context @key=N'CuentaId', @value=?")) {
                Cuenta actual = Sesion.actual();
                if (actual == null || Sesion.expirada()) contexto.setNull(1, java.sql.Types.BIGINT); else contexto.setLong(1, actual.id());
                contexto.execute();
            } catch (SQLException ex) { conexion.close(); throw ex; }
            return conexion;
        }
        throw new SQLException("Configura db.local.properties o VULNTRACK_SQL_USER y VULNTRACK_SQL_PASSWORD.");
    }
    @Override
    public void close() {
        // Deregistrar drivers registrados por DriverManager para evitar fugas al parar la app
        try {
            java.util.Enumeration<java.sql.Driver> drivers = DriverManager.getDrivers();
            while (drivers.hasMoreElements()) {
                java.sql.Driver driver = drivers.nextElement();
                try {
                    DriverManager.deregisterDriver(driver);
                } catch (SQLException ignored) {
                    // Ignorar errores individuales al cerrar drivers
                }
            }
        } catch (Exception ignored) {
            // No se pudo limpiar drivers, pero la aplicación puede continuar
        }
    }
}
