package com.demo.VulnTrack;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PasswordHashTest {
 @Test void verificaCredencialesInternasYSalAleatoria(){
  assertTrue(PasswordHash.verificar("Usuario.Prueba2026!".toCharArray(),CredencialesPrueba.HASHES.get("usuario")));
  assertTrue(PasswordHash.verificar("Tecnico.Prueba2026!".toCharArray(),CredencialesPrueba.HASHES.get("tecnico")));
  assertTrue(PasswordHash.verificar("Especialista.Prueba2026!".toCharArray(),CredencialesPrueba.HASHES.get("especialista")));
  assertFalse(PasswordHash.verificar("incorrecta".toCharArray(),CredencialesPrueba.HASHES.get("usuario")));
  String a=PasswordHash.crear("Nueva.Prueba2026!".toCharArray()),b=PasswordHash.crear("Nueva.Prueba2026!".toCharArray());assertNotEquals(a,b);assertTrue(PasswordHash.verificar("Nueva.Prueba2026!".toCharArray(),a));
  assertThrows(IllegalArgumentException.class,()->PasswordHash.crear("corta".toCharArray()));
 }
}
