package com.demo.VulnTrack;

public enum Severidad {
    INFORMATIVA, BAJA, MEDIA, ALTA, CRITICA;

    @Override
    public String toString() {
        return this == CRITICA ? "CRÍTICA" : name();
    }
}
