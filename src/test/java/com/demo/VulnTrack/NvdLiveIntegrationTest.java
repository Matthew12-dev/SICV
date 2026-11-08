package com.demo.VulnTrack;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="VULNTRACK_NVD_INTEGRATION", matches="true")
class NvdLiveIntegrationTest {
    @Test void consultaNvdReal() throws Exception {
        ResultadoCve resultado = new NvdCveClient().consultar("CVE-2024-3094");
        assertTrue(resultado.encontrado()); assertFalse(resultado.rechazado());
        assertEquals("CVE-2024-3094", resultado.cve());
        for (EvaluacionCvss e : resultado.evaluaciones()) {
            assertEquals("4.0", e.procedencia().version());
            assertTrue(e.procedencia().vector().startsWith("CVSS:4.0/"));
        }
        System.out.println("NVD real: " + resultado.cve() + " · evaluaciones CVSS 4.0: " + resultado.evaluaciones().size());
    }
}
