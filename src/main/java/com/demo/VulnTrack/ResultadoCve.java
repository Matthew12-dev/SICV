package com.demo.VulnTrack;

import java.time.Instant;
import java.util.List;

public record ResultadoCve(String cve, boolean encontrado, boolean rechazado, List<String> cwes,
                           List<EvaluacionCvss> evaluaciones, Instant fechaConsulta) {
    public ResultadoCve {
        cwes = List.copyOf(cwes);
        evaluaciones = List.copyOf(evaluaciones);
    }
}
