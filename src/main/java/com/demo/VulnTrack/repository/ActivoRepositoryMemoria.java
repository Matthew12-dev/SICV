package com.demo.VulnTrack.repository;
import com.demo.VulnTrack.Activo;

import com.demo.VulnTrack.config.DatabaseConfig;
import java.util.ArrayList;
import java.util.List;

public final class ActivoRepositoryMemoria implements IActivoRepository {
    private final List<Activo> activos = new ArrayList<>();
    private long siguienteId = 1;
    public synchronized List<Activo> listar() { return List.copyOf(activos); }
    private void validarDuplicado(Activo nuevo) {
        if (activos.stream().anyMatch(a -> a.id() != nuevo.id() && a.direccionIp().equals(nuevo.direccionIp())))
            throw new IllegalArgumentException("La dirección IP ya está registrada.");
    }
    public synchronized Activo guardar(Activo a) {
        Activo nuevo = new Activo(siguienteId, a.hostname(), a.direccionIp(), a.tipo(), a.responsable(),
                a.direccionMac(), a.serial(), a.area(), a.areaId());
        validarDuplicado(nuevo);
        siguienteId++;
        activos.add(nuevo);
        return nuevo;
    }
    public synchronized Activo editar(Activo a) {
        validarDuplicado(a);
        for (int i = 0; i < activos.size(); i++) {
            if (activos.get(i).id() == a.id()) { activos.set(i, a); return a; }
        }
        throw new IllegalArgumentException("El activo ya no existe. Actualiza el inventario.");
    }
    public synchronized void eliminar(long id) {
        if (!activos.removeIf(a -> a.id() == id))
            throw new IllegalArgumentException("El activo ya no existe. Actualiza el inventario.");
    }
}
