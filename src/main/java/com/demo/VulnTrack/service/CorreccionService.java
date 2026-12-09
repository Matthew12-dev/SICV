package com.demo.VulnTrack.service;

import com.demo.VulnTrack.repository.ICorreccionRepository;


import java.util.*;

public final class CorreccionService implements ICorreccionService {
    private final ICorreccionRepository repository;

    public CorreccionService(ICorreccionRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public record Propuesta(long id, String autor, String texto, String resolucion) {
        public String toString() {
            return "#" + id + " · " + autor + " · " + (resolucion == null ? "PENDIENTE" : "REVISADA");
        }
    }

    public void proponer(long hallazgo, String texto) {
        repository.proponer(hallazgo, texto);
    }

    public List<Propuesta> listar(long hallazgo) {
        return repository.listar(hallazgo);
    }

    public void resolver(long hallazgo, long id, String resolucion) {
        repository.resolver(hallazgo, id, resolucion);
    }
}
