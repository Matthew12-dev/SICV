package com.demo.VulnTrack.service;
import com.demo.VulnTrack.CategoriaSoftware;
import com.demo.VulnTrack.Software;

import java.util.*;
import java.time.LocalDate;
public interface ISoftwareService {
    Software registrar(long activoId, CategoriaSoftware categoria, String nombre, String version, String estado);
    Software editar(long activoId, long swId, CategoriaSoftware categoria, String nombre, String version, String estado);
    void eliminar(long activoId, long swId);
}
