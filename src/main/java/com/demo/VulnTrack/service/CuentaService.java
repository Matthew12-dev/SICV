package com.demo.VulnTrack.service;

import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.Rol;
import com.demo.VulnTrack.repository.ICuentaRepository;


import java.util.*;

public final class CuentaService implements ICuentaService {
    private final ICuentaRepository repository;

    public CuentaService(ICuentaRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public List<Cuenta> listar() {
        return repository.listar();
    }

    public boolean activa(long id) {
        return repository.activa(id);
    }

    public void guardar(long id, String usuario, String nombre, String correo, Rol rol, boolean activa, boolean gestiona, String especialidad, String areasHistoricasIgnoradas, char[] nueva, char[] claveAdmin) {
        repository.guardar(id, usuario, nombre, correo, rol, activa, gestiona, especialidad, areasHistoricasIgnoradas, nueva, claveAdmin);
    }
}
