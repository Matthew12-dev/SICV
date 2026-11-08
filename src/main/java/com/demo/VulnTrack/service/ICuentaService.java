package com.demo.VulnTrack.service;
import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.Rol;

import java.util.*;
import java.time.LocalDate;
public interface ICuentaService {
    List<Cuenta> listar();
    boolean activa(long id);
    void guardar(long id,String usuario,String nombre,String correo,Rol rol,boolean activa,boolean gestiona,String especialidad,String areasHistoricasIgnoradas,char[] nueva,char[] claveAdmin);
}
