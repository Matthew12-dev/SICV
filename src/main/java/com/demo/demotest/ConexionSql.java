package com.demo.demotest;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public final class ConexionSql {
    private ConexionSql() { }

    public static Connection abrir() throws SQLException {
        Properties local = new Properties();
        Path archivo = Path.of("db.local.properties");
        if (Files.exists(archivo)) {
            try (InputStream entrada = Files.newInputStream(archivo)) {
                local.load(entrada);
            } catch (IOException ex) {
                throw new SQLException("No se pudo leer db.local.properties.", ex);
            }
        }
        String url = System.getenv().getOrDefault("DEMOTEST_SQL_URL",
                local.getProperty("url", "jdbc:sqlserver://127.0.0.1:14330;databaseName=DemoTest;"
                + "encrypt=true;trustServerCertificate=true;"
                + "loginTimeout=5;socketTimeout=15000;applicationName=DemoTest"));
        String usuario = System.getenv().getOrDefault("DEMOTEST_SQL_USER", local.getProperty("user", ""));
        if (usuario != null && !usuario.isBlank()) {
            return DriverManager.getConnection(url, usuario,
                    System.getenv().getOrDefault("DEMOTEST_SQL_PASSWORD", local.getProperty("password", "")));
        }
        throw new SQLException("Configura db.local.properties o DEMOTEST_SQL_USER y DEMOTEST_SQL_PASSWORD.");
    }
}
