package com.demo.VulnTrack.service;
import com.demo.VulnTrack.Activo;
import com.demo.VulnTrack.TipoActivo;

import java.util.*;
import java.time.LocalDate;
public interface IInventarioService {
    List<Activo> listar();
    Activo registrar(String hostname, String ip, TipoActivo tipo, String responsable);
    Activo registrar(String hostname, String ip, TipoActivo tipo, String responsable,
                            String mac, String serial, String area, String areaId);
    Activo editar(long id, String hostname, String ip, TipoActivo tipo, String responsable,
                         String mac, String serial, String area, String areaId);
    void eliminar(long id);
}
