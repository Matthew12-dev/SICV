package com.demo.VulnTrack.service;

import com.demo.VulnTrack.Cuenta;

import java.util.*;

public interface IAutenticacionService {
    Cuenta entrar(String identificador, char[] clave);

    void salir();

    void cambiarClave(char[] anterior, char[] nueva);
}
