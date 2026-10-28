package com.demo.demotest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "DEMOTEST_SQL_INTEGRATION", matches = "true")
class InventarioSqlIntegrationTest {
    @Test
    void registraRecuperaYRechazaIpDuplicada() throws Exception {
        String nombre = "prueba-integracion-" + UUID.randomUUID();
        String ip = "198.18.254.253";
        long id = -1;
        InventarioService servicio = new InventarioService(new ActivoRepositorySqlServer());
        try {
            Activo activo = servicio.registrar(nombre, ip, TipoActivo.SERVIDOR, "Validación automática áéñ");
            id = activo.id();
            assertTrue(id > 0);
            // Otra instancia y otra conexión deben recuperar la fila persistida.
            assertTrue(new ActivoRepositorySqlServer().listar().contains(activo));
            IllegalArgumentException duplicado = assertThrows(IllegalArgumentException.class,
                    () -> servicio.registrar(nombre, ip, TipoActivo.ROUTER, "Prueba"));
            assertEquals("La dirección IP ya está registrada.", duplicado.getMessage());
        } finally {
            if (id > 0) {
                try (Connection conexion = ConexionSql.abrir();
                     PreparedStatement borrar = conexion.prepareStatement(
                             "DELETE FROM dbo.Inventario WHERE Id = ? AND Hostname = ?")) {
                    borrar.setLong(1, id);
                    borrar.setNString(2, nombre);
                    borrar.executeUpdate();
                }
            }
        }
    }
}
