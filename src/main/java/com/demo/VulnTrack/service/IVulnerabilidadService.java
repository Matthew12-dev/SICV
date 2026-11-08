package com.demo.VulnTrack.service;
import com.demo.VulnTrack.CvssProcedencia;
import com.demo.VulnTrack.EstadoVulnerabilidad;
import com.demo.VulnTrack.Severidad;
import com.demo.VulnTrack.Vulnerabilidad;

import java.util.*;
import java.time.LocalDate;
public interface IVulnerabilidadService {
    Vulnerabilidad guardar(long swId, long id, String cve, String cwe, String titulo, Severidad severidad,
            String score, EstadoVulnerabilidad estado, LocalDate fecha);
    Vulnerabilidad guardar(long swId, long id, String cve, String cwe, String titulo, Severidad severidad,
            String score, EstadoVulnerabilidad estado, LocalDate fecha, CvssProcedencia procedencia);
    void eliminar(long swId, long id);
}
