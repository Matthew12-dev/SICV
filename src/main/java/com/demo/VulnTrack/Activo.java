package com.demo.VulnTrack;

public record Activo(long id, String hostname, String direccionIp, TipoActivo tipo, String responsable,
                     String direccionMac, String serial, String area, String areaId) {
    public Activo {
        if (direccionIp != null && direccionIp.isBlank()) direccionIp = null;
        if (direccionMac != null && direccionMac.isBlank()) direccionMac = null;
    }

    public Activo(long id, String hostname, String direccionIp, TipoActivo tipo, String responsable) {
        this(id, hostname, direccionIp, tipo, responsable, null, "", "", "");
    }

    public String direccionRed() {
        return direccionIp != null ? direccionIp : direccionMac;
    }
}
