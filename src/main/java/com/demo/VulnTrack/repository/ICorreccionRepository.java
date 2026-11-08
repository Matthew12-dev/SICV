package com.demo.VulnTrack.repository;
import com.demo.VulnTrack.service.CorreccionService;

import com.demo.VulnTrack.config.DatabaseConfig;
import java.util.*;
import java.time.LocalDate;
import com.demo.VulnTrack.service.CorreccionService.Propuesta;
public interface ICorreccionRepository {
 void proponer(long hallazgo,String texto);
 List<Propuesta> listar(long hallazgo);
 void resolver(long hallazgo,long id,String resolucion);
}
