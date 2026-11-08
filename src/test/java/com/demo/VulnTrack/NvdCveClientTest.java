package com.demo.VulnTrack;

import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class NvdCveClientTest {
    static final String CVE = "CVE-2024-3094";
    static final String VECTOR = "CVSS:4.0/AV:N/AC:L/AT:N/PR:N/UI:N/VC:H/VI:H/VA:H/SC:N/SI:N/SA:N";
    static String metrica(String fuente, String tipo, String score, String severidad) {
        return "{\"source\":\"" + fuente + "\",\"type\":\"" + tipo + "\",\"cvssData\":{\"version\":\"4.0\",\"baseScore\":" + score
                + ",\"baseSeverity\":\"" + severidad + "\",\"vectorString\":\"" + VECTOR + "\"}}";
    }
    static String json(String metricas) {
        return "{\"vulnerabilities\":[{\"cve\":{\"id\":\"" + CVE + "\",\"vulnStatus\":\"Analyzed\","
                + "\"weaknesses\":[{\"description\":[{\"value\":\"NVD-CWE-noinfo\"},{\"value\":\"CWE-79\"}]}],"
                + "\"metrics\":{\"cvssMetricV31\":[{\"cvssData\":{\"baseScore\":10}}],\"cvssMetricV40\":[" + metricas + "]}}}]}";
    }
    @Test void obtieneSoloV40ConservaFuentesYCache() throws Exception {
        AtomicInteger llamadas = new AtomicInteger();
        NvdCveClient client = new NvdCveClient(cve -> {
            llamadas.incrementAndGet(); assertEquals(CVE, cve);
            return new NvdCveClient.Respuesta(200, json(metrica("cna@example.org", "Primary", "8.1", "HIGH") + ","
                    + metrica("nvd@nist.gov", "Secondary", "9.8", "CRITICAL")), "");
        });
        ResultadoCve resultado = client.consultar(" cve-2024-3094 ");
        assertEquals(2, resultado.evaluaciones().size()); assertEquals(java.util.List.of("CWE-79"), resultado.cwes());
        assertEquals("8.1", resultado.evaluaciones().getFirst().score().toPlainString());
        assertEquals("cna@example.org", resultado.evaluaciones().getFirst().procedencia().fuente());
        assertEquals(VECTOR, resultado.evaluaciones().getFirst().procedencia().vector());
        assertSame(resultado, client.consultar(CVE)); assertEquals(1, llamadas.get());
        assertThrows(IllegalArgumentException.class, () -> client.consultar("../../x")); assertEquals(1, llamadas.get());
    }
    @Test void distingueAusenciaRechazoYCero() throws Exception {
        assertFalse(NvdCveClient.interpretar(CVE, "{\"vulnerabilities\":[]}").encontrado());
        ResultadoCve sin = NvdCveClient.interpretar(CVE, json(""));
        assertTrue(sin.encontrado()); assertTrue(sin.evaluaciones().isEmpty());
        assertTrue(NvdCveClient.interpretar(CVE, json("").replace("Analyzed", "Rejected")).rechazado());
        ResultadoCve cero = NvdCveClient.interpretar(CVE, json(metrica("cna", "Primary", "0.0", "NONE")));
        assertEquals(Severidad.INFORMATIVA, cero.evaluaciones().getFirst().severidad());
        assertEquals(0, cero.evaluaciones().getFirst().score().signum());
    }
    @Test void rechazaJsonIncorrectoYMetricasInvalidas() {
        assertThrows(IOException.class, () -> NvdCveClient.interpretar(CVE, "<html>Error</html>"));
        assertThrows(IOException.class, () -> NvdCveClient.interpretar(CVE, "{}"));
        assertThrows(IOException.class, () -> NvdCveClient.interpretar("CVE-2024-9999", json("")));
        assertThrows(IOException.class, () -> NvdCveClient.interpretar(CVE, json(metrica("cna", "Primary", "11", "CRITICAL"))));
    }
    @Test void reintentaTemporalUnaVezYRespetaLimite() throws Exception {
        AtomicInteger llamadas = new AtomicInteger();
        NvdCveClient client = new NvdCveClient(cve -> llamadas.incrementAndGet() == 1
                ? new NvdCveClient.Respuesta(503, "", "0") : new NvdCveClient.Respuesta(200, json(""), ""));
        assertTrue(client.consultar(CVE).encontrado()); assertEquals(2, llamadas.get());
        AtomicInteger limite = new AtomicInteger();
        NvdCveClient limitado = new NvdCveClient(cve -> { limite.incrementAndGet(); return new NvdCveClient.Respuesta(429, "", "60"); });
        assertThrows(IOException.class, () -> limitado.consultar(CVE)); assertEquals(1, limite.get());
        assertThrows(IOException.class, () -> new NvdCveClient(cve -> new NvdCveClient.Respuesta(403, "", "")).consultar(CVE));
    }
}
