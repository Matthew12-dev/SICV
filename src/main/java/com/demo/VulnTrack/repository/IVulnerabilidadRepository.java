package com.demo.VulnTrack.repository;

import com.demo.VulnTrack.Vulnerabilidad;


import java.util.List;

public interface IVulnerabilidadRepository {
    List<Vulnerabilidad> listar(long swId);

    Vulnerabilidad guardar(Vulnerabilidad v);

    Vulnerabilidad editar(Vulnerabilidad v);

    void eliminar(long swId, long id);
}
