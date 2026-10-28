package com.demo.demotest;

import java.util.List;

public interface ActivoRepository {
    List<Activo> listar();
    Activo guardar(String hostname, String ip, TipoActivo tipo, String responsable);
}
