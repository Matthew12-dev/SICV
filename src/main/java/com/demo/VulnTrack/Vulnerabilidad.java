package com.demo.VulnTrack;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Vulnerabilidad(long id, long definicionId, long swId, String cve, String cwe, String titulo,
                             Severidad severidad, BigDecimal score, EstadoVulnerabilidad estado,
                             LocalDate fechaDeteccion, CvssProcedencia procedencia, String observaciones) {
    public Vulnerabilidad(long id, long definicionId, long swId, String cve, String cwe, String titulo, Severidad severidad, BigDecimal score, EstadoVulnerabilidad estado, LocalDate fechaDeteccion, CvssProcedencia procedencia) {
        this(id, definicionId, swId, cve, cwe, titulo, severidad, score, estado, fechaDeteccion, procedencia, null);
    }

    public Vulnerabilidad(long id, long definicionId, long swId, String cve, String cwe, String titulo, Severidad severidad, BigDecimal score, EstadoVulnerabilidad estado, LocalDate fechaDeteccion) {
        this(id, definicionId, swId, cve, cwe, titulo, severidad, score, estado, fechaDeteccion, null);
    }
}
