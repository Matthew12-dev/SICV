package com.demo.VulnTrack.service;

import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.InformeMitigacion;
import com.demo.VulnTrack.Software;
import com.demo.VulnTrack.Ticket;
import com.demo.VulnTrack.repository.ITicketRepository;


import java.util.*;
import java.time.LocalDate;

public final class TicketService implements ITicketService {
    private final ITicketRepository repository;

    public TicketService(ITicketRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public List<Ticket> listar() {
        return repository.listar();
    }

    public int carga(long especialista) {
        return repository.carga(especialista);
    }

    public Software software(long ticket) {
        return repository.software(ticket);
    }

    public List<Cuenta> especialistas(long hallazgo) {
        return repository.especialistas(hallazgo);
    }

    public List<Cuenta> equipo(long ticket) {
        return repository.equipo(ticket);
    }

    public void guardarEquipo(long ticket, Set<Long> anterior, Set<Long> seleccionado) {
        repository.guardarEquipo(ticket, Set.copyOf(anterior), Set.copyOf(seleccionado));
    }

    public long crear(long hallazgo, long especialista, String descripcion, String prioridad, LocalDate objetivo) {
        return repository.crear(hallazgo, especialista, descripcion, prioridad, objetivo);
    }

    public void transicion(long id, String accion, String comentario, Long destino) {
        repository.transicion(id, accion, comentario, destino);
    }

    public void eliminar(long id) {
        repository.eliminar(id);
    }

    public void presentar(long id, InformeMitigacion informe) {
        repository.presentar(id, informe);
    }

    public String detalle(long id) {
        return repository.detalle(id);
    }

    public Map<Long, String> adjuntos(long ticket) {
        return repository.adjuntos(ticket);
    }

    public byte[] descargar(long ticket, long evidencia) {
        return repository.descargar(ticket, evidencia);
    }
}
