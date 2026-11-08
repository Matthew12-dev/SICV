package com.demo.VulnTrack;
import java.time.LocalDate;
public record InformeMitigacion(String accion,String detalle,String versionAnterior,String versionPosterior,LocalDate fecha,
 String metodo,String resultado,String riesgo,String evidencia,String nombreArchivo,byte[] archivo){
 public InformeMitigacion{archivo=archivo==null?null:archivo.clone();}
 @Override public byte[] archivo(){return archivo==null?null:archivo.clone();}
}
