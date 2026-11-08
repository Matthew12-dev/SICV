package com.demo.VulnTrack.repository;
import com.demo.VulnTrack.Cuenta;

import com.demo.VulnTrack.config.DatabaseConfig;
import java.util.*;
import java.time.LocalDate;
public interface IAutenticacionRepository {
 Cuenta entrar(String identificador,char[] clave);
 void salir();
 void cambiarClave(char[] anterior,char[] nueva);
}
