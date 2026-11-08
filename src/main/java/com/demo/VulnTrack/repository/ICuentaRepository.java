package com.demo.VulnTrack.repository;
import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.Rol;

import com.demo.VulnTrack.config.DatabaseConfig;
import java.util.*;
import java.time.LocalDate;
public interface ICuentaRepository {
 List<Cuenta> listar();
 boolean activa(long id);
 void guardar(long id,String usuario,String nombre,String correo,Rol rol,boolean activa,boolean gestiona,String especialidad,String areasHistoricasIgnoradas,char[] nueva,char[] claveAdmin);
}
