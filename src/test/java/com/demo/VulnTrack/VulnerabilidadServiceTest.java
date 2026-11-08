package com.demo.VulnTrack;
import com.demo.VulnTrack.service.IVulnerabilidadService;
import com.demo.VulnTrack.service.VulnerabilidadService;

import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;
class VulnerabilidadServiceTest {
 @Test void validaScoreIdentificadoresYCampos(){
  IVulnerabilidadService s=new VulnerabilidadService(new VulnerabilidadRepositoryPrueba());LocalDate fecha=LocalDate.now();
  for(String score:new String[]{"-1","10.1","11","9.99","NaN"})assertThrows(IllegalArgumentException.class,()->s.guardar(1,0,"","","Título",Severidad.ALTA,score,EstadoVulnerabilidad.NO_MITIGADO,fecha));
  assertThrows(IllegalArgumentException.class,()->s.guardar(1,0,"CVE-x","","Título",Severidad.ALTA,"1",EstadoVulnerabilidad.NO_MITIGADO,fecha));
  assertThrows(IllegalArgumentException.class,()->s.guardar(1,0,"","CWE-x","Título",Severidad.ALTA,"1",EstadoVulnerabilidad.NO_MITIGADO,fecha));
  assertThrows(IllegalArgumentException.class,()->s.guardar(1,0,"",""," ",Severidad.ALTA,"1",EstadoVulnerabilidad.NO_MITIGADO,fecha));
  assertThrows(IllegalArgumentException.class,()->s.guardar(1,0,"","","Título",Severidad.ALTA,"1",EstadoVulnerabilidad.NO_MITIGADO,null));
  Vulnerabilidad v=s.guardar(1,0," cve-2026-12345 "," cwe-79 "," Título ",Severidad.ALTA,"8,1",EstadoVulnerabilidad.NO_MITIGADO,fecha);
  assertEquals("CVE-2026-12345",v.cve());assertEquals("CWE-79",v.cwe());assertEquals("8.1",v.score().toPlainString());
  Vulnerabilidad sinScore=s.guardar(1,0,"","","Sin evaluación",null,"",EstadoVulnerabilidad.NO_MITIGADO,fecha);
  assertNull(sinScore.score());assertNull(sinScore.severidad());
  assertThrows(IllegalArgumentException.class,()->s.guardar(1,0,"","","Título",null,"8.1",EstadoVulnerabilidad.NO_MITIGADO,fecha));
  assertDoesNotThrow(()->s.guardar(1,0,"","","Sin CVE",Severidad.INFORMATIVA,"0",EstadoVulnerabilidad.MITIGADO,fecha));
 }
}
