package com.demo.VulnTrack.service;

import com.demo.VulnTrack.CvssProcedencia;
import com.demo.VulnTrack.EstadoVulnerabilidad;
import com.demo.VulnTrack.Severidad;
import com.demo.VulnTrack.Vulnerabilidad;
import com.demo.VulnTrack.repository.IVulnerabilidadRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;

public final class VulnerabilidadService implements IVulnerabilidadService {
    private final IVulnerabilidadRepository repository;

    public VulnerabilidadService(IVulnerabilidadRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public Vulnerabilidad guardar(long swId, long id, String cve, String cwe, String titulo, Severidad severidad, String score, EstadoVulnerabilidad estado, LocalDate fecha) {
        return guardar(swId, id, cve, cwe, titulo, severidad, score, estado, fecha, null, null);
    }

    public Vulnerabilidad guardar(long swId, long id, String cve, String cwe, String titulo, Severidad severidad, String score, EstadoVulnerabilidad estado, LocalDate fecha, CvssProcedencia procedencia, String observaciones) {
        if (swId <= 0 || id < 0) throw new IllegalArgumentException("Selecciona un software válido.");
        cve = limpio(cve).toUpperCase(Locale.ROOT);
        cwe = limpio(cwe).toUpperCase(Locale.ROOT);
        if (!cve.isEmpty() && !cve.matches("CVE-[0-9]{4}-[0-9]{4,}"))
            throw new IllegalArgumentException("CVE inválido. Ejemplo: CVE-2025-12345.");
        if (cve.length() > 40) throw new IllegalArgumentException("CVE admite hasta 40 caracteres.");
        if (!cwe.isEmpty() && !cwe.matches("CWE-[0-9]{1,10}"))
            throw new IllegalArgumentException("CWE inválido. Ejemplo: CWE-79.");
        titulo = limpio(titulo);
        if (titulo.isEmpty() || titulo.length() > 255)
            throw new IllegalArgumentException("Título es obligatorio y admite hasta 255 caracteres.");
        if (estado == null || fecha == null)
            throw new IllegalArgumentException("Selecciona estado y fecha de detección.");
        String numero = limpio(score).replace(',', '.');
        if (!numero.isEmpty() && !numero.matches("(?:[0-9]|10)(?:\\.[0-9])?"))
            throw new IllegalArgumentException("CVSS 4.0 Score debe estar entre 0 y 10, con un decimal como máximo.");
        BigDecimal valor = numero.isEmpty() ? null : new BigDecimal(numero);
        if (valor != null && valor.compareTo(BigDecimal.TEN) > 0)
            throw new IllegalArgumentException("CVSS 4.0 Score no puede superar 10.");
        if (valor != null && severidad == null)
            throw new IllegalArgumentException("Selecciona la severidad del score introducido.");
        if (procedencia != null) {
            if (valor == null || cve.isEmpty() || !"4.0".equals(procedencia.version()) || procedencia.vector() == null || !procedencia.vector().startsWith("CVSS:4.0/") || procedencia.vector().length() > 2000 || procedencia.fuente() == null || procedencia.fuente().isBlank() || procedencia.fuente().length() > 255 || procedencia.tipo() == null || procedencia.tipo().length() > 20 || procedencia.fechaConsulta() == null)
                throw new IllegalArgumentException("La procedencia CVSS 4.0 está incompleta. Consulta de nuevo o introduce el score manualmente.");
            procedencia = new CvssProcedencia(procedencia.version(), procedencia.vector(), procedencia.fuente(), procedencia.tipo(), procedencia.fechaConsulta().truncatedTo(java.time.temporal.ChronoUnit.MILLIS));
        }
        if (observaciones != null && observaciones.length() > 2000)
            throw new IllegalArgumentException("Observaciones admite hasta 2000 caracteres.");
        Vulnerabilidad v = new Vulnerabilidad(id, 0, swId, cve, cwe, titulo, severidad, valor, estado, fecha, procedencia, observaciones);
        return id == 0 ? repository.guardar(v) : repository.editar(v);
    }

    public void eliminar(long swId, long id) {
        if (swId <= 0 || id <= 0) throw new IllegalArgumentException("Selecciona una vulnerabilidad válida.");
        repository.eliminar(swId, id);
    }

    private String limpio(String s) {
        return s == null ? "" : s.strip();
    }
}
