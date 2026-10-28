package com.demo.demotest;

public record Activo(long id, String hostname, String direccionIp,
                     TipoActivo tipo, String responsable) {
}
