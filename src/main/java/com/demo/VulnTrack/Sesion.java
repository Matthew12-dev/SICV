package com.demo.VulnTrack;

import java.time.*;

public final class Sesion {
    private static volatile Cuenta cuenta;
    private static volatile long actividad;
    private static final long LIMITE = Duration.ofMinutes(30).toNanos();

    private Sesion() {
    }

    public static synchronized void iniciar(Cuenta c) {
        cuenta = c;
        actividad = System.nanoTime();
    }

    public static Cuenta actual() {
        return cuenta;
    }

    public static boolean expirada() {
        return cuenta != null && System.nanoTime() - actividad > LIMITE;
    }

    public static void actividad() {
        if (cuenta != null && !expirada()) actividad = System.nanoTime();
    }

    public static Cuenta exigir() {
        Cuenta c = cuenta;
        if (c == null || expirada()) throw new SecurityException("Inicia sesión de nuevo.");
        return c;
    }

    public static synchronized void cerrar() {
        cuenta = null;
        actividad = 0;
    }
}
