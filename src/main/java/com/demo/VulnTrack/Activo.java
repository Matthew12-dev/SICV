package com.demo.VulnTrack;

public record Activo(long id, String hostname, String direccionIp, TipoActivo tipo,
                     String responsable, String direccionMac, String serial, String area, String areaId) {
    public Activo(long id, String hostname, String direccionIp, TipoActivo tipo, String responsable) {
        this(id, hostname, direccionIp, tipo, responsable, "", "", "", "");
    }
}
