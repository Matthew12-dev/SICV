package com.demo.VulnTrack.repository;

import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.InformeMitigacion;
import com.demo.VulnTrack.Software;
import com.demo.VulnTrack.Ticket;


import java.util.*;
import java.time.LocalDate;

public interface ITicketRepository {
    List<Ticket> listar();

    int carga(long especialista);

    Software software(long ticket);

    List<Cuenta> especialistas(long hallazgo);

    List<Cuenta> equipo(long ticket);

    void guardarEquipo(long ticket, Set<Long> anterior, Set<Long> seleccionado);

    long crear(long hallazgo, long especialista, String descripcion, String prioridad, LocalDate objetivo);

    void transicion(long id, String accion, String comentario, Long destino);

    void eliminar(long id);

    void presentar(long id, InformeMitigacion informe);

    String detalle(long id);

    Map<Long, String> adjuntos(long ticket);

    byte[] descargar(long ticket, long evidencia);
}
