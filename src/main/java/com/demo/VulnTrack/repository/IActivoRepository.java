package com.demo.VulnTrack.repository;
import com.demo.VulnTrack.Activo;
import com.demo.VulnTrack.TipoActivo;

import com.demo.VulnTrack.config.DatabaseConfig;
import java.util.List;

public interface IActivoRepository {
    List<Activo> listar();
    default Activo guardar(String hostname, String ip, TipoActivo tipo, String responsable) {
        return guardar(new Activo(0, hostname, ip, tipo, responsable));
    }
    Activo guardar(Activo activo);
    Activo editar(Activo activo);
    void eliminar(long id);
}
