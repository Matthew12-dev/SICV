package com.demo.VulnTrack;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public record InformeMitigacion(String accion, String detalle, String versionAnterior, String versionPosterior,
                                LocalDate fecha, String metodo, String resultado, String riesgo, String evidencia,
                                List<Adjunto> adjuntos) {
    public InformeMitigacion {
        adjuntos = List.copyOf(adjuntos);
    }

    public InformeMitigacion(String accion, String detalle, String versionAnterior, String versionPosterior, LocalDate fecha, String metodo, String resultado, String riesgo, String evidencia, String nombreArchivo, byte[] archivo) {
        this(accion, detalle, versionAnterior, versionPosterior, fecha, metodo, resultado, riesgo, evidencia, archivo == null ? List.of() : List.of(new Adjunto(nombreArchivo, archivo)));
    }

    public byte[] archivo() {
        return adjuntos.isEmpty() ? null : adjuntos.getFirst().contenido();
    }

    public record Adjunto(String nombre, byte[] contenido) {
        public Adjunto {
            Objects.requireNonNull(contenido);
            contenido = contenido.clone();
        }

        @Override
        public byte[] contenido() {
            return contenido.clone();
        }
    }
}
