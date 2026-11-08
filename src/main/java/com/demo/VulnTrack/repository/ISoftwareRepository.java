package com.demo.VulnTrack.repository;
import com.demo.VulnTrack.Software;

import com.demo.VulnTrack.config.DatabaseConfig;
import java.util.List;

public interface ISoftwareRepository {
    List<Software> listarPorActivo(long activoId);
    default Software guardar(Software software) { throw new UnsupportedOperationException("Repositorio de solo consulta."); }
    default Software editar(Software software) { throw new UnsupportedOperationException("Repositorio de solo consulta."); }
    default void eliminar(long activoId, long swId) { throw new UnsupportedOperationException("Repositorio de solo consulta."); }
}
