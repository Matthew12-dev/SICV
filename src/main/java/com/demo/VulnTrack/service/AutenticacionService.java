package com.demo.VulnTrack.service;

import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.repository.IAutenticacionRepository;


import java.util.*;

public final class AutenticacionService implements IAutenticacionService {
    private final IAutenticacionRepository repository;

    public AutenticacionService(IAutenticacionRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public Cuenta entrar(String identificador, char[] clave) {
        return repository.entrar(identificador, clave);
    }

    public void salir() {
        repository.salir();
    }

    public void cambiarClave(char[] anterior, char[] nueva) {
        repository.cambiarClave(anterior, nueva);
    }
}
