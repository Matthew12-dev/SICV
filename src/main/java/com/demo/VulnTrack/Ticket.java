package com.demo.VulnTrack;

import java.time.LocalDate;

public record Ticket(long id, long hallazgoId, long tecnicoId, long especialistaId, String tecnico, String especialista,
                     String activo, String software, String vulnerabilidad, String estado, String prioridad,
                     LocalDate fechaObjetivo, String descripcion, String versionSoftware) {
    @Override
    public String toString() {
        return "Ticket #" + id + " · " + estado + " · " + vulnerabilidad;
    }
}
