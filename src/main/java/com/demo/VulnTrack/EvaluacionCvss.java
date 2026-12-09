package com.demo.VulnTrack;

import java.math.BigDecimal;

public record EvaluacionCvss(BigDecimal score, Severidad severidad, CvssProcedencia procedencia) {
    @Override
    public String toString() {
        return score.toPlainString() + " · " + severidad + " · " + procedencia.fuente() + " · " + procedencia.tipo();
    }
}
