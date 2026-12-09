package com.demo.VulnTrack;

import com.demo.VulnTrack.config.AppContext;

/**
 * Fachada de autorización: las consultas pertenecen al repositorio inyectado.
 */
public final class Seguridad {
    private Seguridad() {
    }

    public static Cuenta cuenta() {
        return AppContext.getInstance().getSeguridadRepository().cuenta();
    }

    public static void rol(Rol... roles) {
        AppContext.getInstance().getSeguridadRepository().rol(roles);
    }

    public static boolean es(Rol... roles) {
        return AppContext.getInstance().getSeguridadRepository().es(roles);
    }

    public static void activo(long id) {
        AppContext.getInstance().getSeguridadRepository().activo(id);
    }

    public static void software(long id) {
        AppContext.getInstance().getSeguridadRepository().software(id);
    }

    public static void hallazgo(long id) {
        AppContext.getInstance().getSeguridadRepository().hallazgo(id);
    }
}
