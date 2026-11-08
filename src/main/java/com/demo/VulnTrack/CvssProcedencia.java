package com.demo.VulnTrack;
import java.time.Instant;

/** Procedencia de una evaluación importada; null identifica una evaluación manual. */
public record CvssProcedencia(String version, String vector, String fuente, String tipo, Instant fechaConsulta) { }
