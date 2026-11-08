package com.demo.VulnTrack.service;
import com.demo.VulnTrack.Cuenta;

import java.util.*;
import java.time.LocalDate;
public interface IAutenticacionService {
    Cuenta entrar(String identificador,char[] clave);
    void salir();
    void cambiarClave(char[] anterior,char[] nueva);
}
