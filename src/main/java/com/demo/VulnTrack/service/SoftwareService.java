package com.demo.VulnTrack.service;

import com.demo.VulnTrack.CategoriaSoftware;
import com.demo.VulnTrack.Software;
import com.demo.VulnTrack.repository.ISoftwareRepository;


import java.util.Objects;

public final class SoftwareService implements ISoftwareService {
    private final ISoftwareRepository repository;

    public SoftwareService(ISoftwareRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public Software registrar(long activoId, CategoriaSoftware categoria, String nombre, String version, String estado) {
        return repository.guardar(validar(activoId, 0, categoria, nombre, version, estado));
    }

    public Software editar(long activoId, long swId, CategoriaSoftware categoria, String nombre, String version, String estado) {
        id(swId);
        return repository.editar(validar(activoId, swId, categoria, nombre, version, estado));
    }

    public void eliminar(long activoId, long swId) {
        id(activoId);
        id(swId);
        repository.eliminar(activoId, swId);
    }

    private void id(long id) {
        if (id <= 0) throw new IllegalArgumentException("Selecciona un registro válido.");
    }

    private Software validar(long activoId, long swId, CategoriaSoftware categoria, String nombre, String version, String estado) {
        id(activoId);
        if (categoria == null) throw new IllegalArgumentException("Selecciona la categoría.");
        return new Software(activoId, swId, categoria, texto(nombre, 255, "Nombre"), texto(version, 100, "Versión"), texto(estado, 100, "Estado"));
    }

    private String texto(String valor, int limite, String campo) {
        if (valor == null || valor.isBlank()) throw new IllegalArgumentException("Complete el campo " + campo + ".");
        String limpio = valor.strip();
        if (limpio.length() > limite)
            throw new IllegalArgumentException(campo + " admite hasta " + limite + " caracteres.");
        return limpio;
    }
}
