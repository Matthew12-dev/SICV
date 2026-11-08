package com.demo.VulnTrack;
import com.demo.VulnTrack.repository.IVulnerabilidadRepository;

import java.util.*;
final class VulnerabilidadRepositoryPrueba implements IVulnerabilidadRepository {
 private final List<Vulnerabilidad> lista=new ArrayList<>();private long siguiente=1;
 public synchronized List<Vulnerabilidad> listar(long swId){return lista.stream().filter(v->v.swId()==swId).toList();}
 public synchronized Vulnerabilidad guardar(Vulnerabilidad v){Vulnerabilidad r=new Vulnerabilidad(siguiente,siguiente++,v.swId(),v.cve(),v.cwe(),v.titulo(),v.severidad(),v.score(),v.estado(),v.fechaDeteccion(),v.procedencia());lista.add(r);return r;}
 public synchronized Vulnerabilidad editar(Vulnerabilidad v){for(int i=0;i<lista.size();i++)if(lista.get(i).id()==v.id()&&lista.get(i).swId()==v.swId()){lista.set(i,v);return v;}throw new IllegalArgumentException("Ausente");}
 public synchronized void eliminar(long swId,long id){if(!lista.removeIf(v->v.id()==id&&v.swId()==swId))throw new IllegalArgumentException("Ausente");}
}
