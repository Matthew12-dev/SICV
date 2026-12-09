package com.demo.VulnTrack;

/**
 * Una instalación de software pertenece a un único activo.
 */
public record Software(long activoId, long swId, CategoriaSoftware categoria, String nombre, String version,
                       String estado) {
}
