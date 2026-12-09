package com.demo.VulnTrack;

public enum EstadoVulnerabilidad {
    MITIGADO, NO_MITIGADO;

    @Override
    public String toString() {
        return name().replace('_', ' ');
    }
}
