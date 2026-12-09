package com.demo.VulnTrack;

public record Area(String id, String nombre, Long cuentaId, String cuenta) {
    @Override
    public String toString() {
        return id.isEmpty() ? nombre : nombre + " · " + id;
    }
}
