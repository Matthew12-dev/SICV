package com.demo.VulnTrack.config;

import com.demo.VulnTrack.Sesion;

import java.sql.Types;

import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Enumeration;

public class DatabaseConfig implements AutoCloseable {

    /*
     * authenticationScheme=NTLM  → autenticación Windows pura Java (sin DLL nativa).
     * trustServerCertificate=true → evita error de certificado SSL en entornos locales.
     *
     * Si sigue fallando por TCP/IP deshabilitado en SQL Express:
     *   1. Abre "Administrador de configuración de SQL Server"
     *   2. Configuración de red de SQL Server -> Protocolos de SQLEXPRESS
     *   3. Habilita "TCP/IP" y reinicia el servicio SQL Server (SQLEXPRESS).
     */

    private static final String URL =
            /*
             * "jdbc:sqlserver://localhost:14330;"
             *        + "instanceName=CIB02SQLSERVER;"
             *        + "databaseName=VULNTRACK;"
             *        + "user=VulnTrack_inventario;"
             *        + "password=13ED9078275A38A94A1E74FF179FA4EE646B601AA649E345a!9;"
             *        + "trustServerCertificate=true;"
             *        + "encrypt=false;";
             */

            "jdbc:sqlserver://localhost:14330;"
                    + "instanceName=CIB02SQLSERVER;"
                    + "databaseName=VULNTRACK;"
                    + "user=VulnTrack_inventario;"
                    + "password=13ED9078275A38A94A1E74FF179FA4EE646B601AA649E345a!9;"
                    + "trustServerCertificate=true;"
                    + "encrypt=false;";

    public Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(URL);

        try (var consulta = conn.prepareStatement("EXEC sys.sp_set_session_context @key=N'CuentaId', @value=?")) {
            var cuenta = Sesion.actual();

            if (cuenta == null || Sesion.expirada()) {
                consulta.setNull(1, Types.BIGINT);
            } else {
                consulta.setLong(1, cuenta.id());
            }
            consulta.execute();
        } catch (SQLException error) {
            try {
                conn.close();
            } catch (SQLException errorDeCierre) {
                error.addSuppressed(errorDeCierre);
            }
            throw error;
        }

        return conn;
    }

    @Override
    public void close() {
        // Deregistrar drivers registrados por DriverManager para evitar fugas al parar la app
        try {
            Enumeration<Driver> drivers = DriverManager.getDrivers();
            while (drivers.hasMoreElements()) {
                Driver driver = drivers.nextElement();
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