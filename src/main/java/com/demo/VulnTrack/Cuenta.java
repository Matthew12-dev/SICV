package com.demo.VulnTrack;

public record Cuenta(long id, String usuario, String nombre, String correo, Rol rol, boolean administraCuentas,
                     boolean cambiarClave, String especialidad) {
    @Override
    public String toString() {
        return nombre + " · " + usuario + " · " + especialidad;
    }
}
