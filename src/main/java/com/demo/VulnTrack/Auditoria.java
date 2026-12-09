package com.demo.VulnTrack;

import java.time.LocalDateTime;

public record Auditoria(long id, LocalDateTime fecha, String accion, String entidad, String actor, String especialistas,
                        String detalle) {
}
