package com.demo.demotest;

import java.util.ArrayList;
import java.util.List;

/** Repositorio de demostración: sus datos duran mientras la aplicación está abierta. */
public final class ActivoRepositoryMemoria implements ActivoRepository {
    private final List<Activo> activos = new ArrayList<>();
    private long siguienteId = 1;

    @Override
    public synchronized List<Activo> listar() {
        return List.copyOf(activos);
    }

    @Override
    public synchronized Activo guardar(String hostname, String ip, TipoActivo tipo, String responsable) {
        if (activos.stream().anyMatch(activo -> activo.direccionIp().equals(ip))) {
            throw new IllegalArgumentException("La dirección IP ya está registrada.");
        }
        Activo activo = new Activo(siguienteId++, hostname, ip, tipo, responsable);
        activos.add(activo);
        return activo;
    }
}
