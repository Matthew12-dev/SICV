package com.demo.VulnTrack;

public enum TipoActivo {
    SERVIDOR, COMPUTADORA, ROUTER, SWITCH, ACCESS_POINT("ACCESS POINT"), IMPRESORA, VIDEOCAMARA("VIDEOCÁMARA"), TELEFONO("TELÉFONO"), DISPOSITIVO_IOT("DISPOSITIVO IoT"), UPS;

    private final String etiqueta;

    TipoActivo() {
        this.etiqueta = name();
    }

    TipoActivo(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}
