package com.demo.VulnTrack;

public enum CategoriaSoftware {
    OS, FIRMWARE, APLICACION("APLICACIÓN"), CONTROLADOR, ANTIVIRUS, UTILIDAD, OTRO;
    private final String etiqueta;

    CategoriaSoftware() {
        etiqueta = name();
    }

    CategoriaSoftware(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}
