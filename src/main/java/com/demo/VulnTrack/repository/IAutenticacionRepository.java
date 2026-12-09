package com.demo.VulnTrack.repository;

import com.demo.VulnTrack.Cuenta;


import java.util.*;

public interface IAutenticacionRepository {
    Cuenta entrar(String identificador, char[] clave);

    void salir();

    void cambiarClave(char[] anterior, char[] nueva);
}
