package com.demo.VulnTrack.repository;
import com.demo.VulnTrack.Software;

import com.demo.VulnTrack.config.DatabaseConfig;
import java.util.ArrayList;
import java.util.List;

public final class SoftwareRepositoryMemoria implements ISoftwareRepository {
    private final List<Software> registros = new ArrayList<>();
    private long siguienteId = 1;
    public synchronized List<Software> listarPorActivo(long activoId) {
        return registros.stream().filter(s -> s.activoId() == activoId).toList();
    }
    public synchronized Software guardar(Software s) {
        Software nuevo = new Software(s.activoId(), siguienteId++, s.categoria(), s.nombre(), s.version(), s.estado());
        registros.add(nuevo); return nuevo;
    }
    public synchronized Software editar(Software s) {
        for (int i = 0; i < registros.size(); i++) {
            Software previo = registros.get(i);
            if (previo.activoId() == s.activoId() && previo.swId() == s.swId()) { registros.set(i, s); return s; }
        }
        throw new IllegalArgumentException("El software ya no existe en este activo.");
    }
    public synchronized void eliminar(long activoId, long swId) {
        if (!registros.removeIf(s -> s.activoId() == activoId && s.swId() == swId))
            throw new IllegalArgumentException("El software ya no existe en este activo.");
    }
}
