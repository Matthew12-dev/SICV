package com.demo.VulnTrack;

import com.google.gson.*;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Cliente NVD 2.0; solo importa cvssMetricV40 y conserva cada evaluador.
 */
public final class NvdCveClient implements CveClient {
    private static final String ENDPOINT = "https://services.nvd.nist.gov/rest/json/cves/2.0?cveId=";
    private static final Duration TTL = Duration.ofHours(6);
    private static final int MAX_CACHE = 128;

    record Respuesta(int status, String body, String retryAfter) {
    }

    @FunctionalInterface
    interface Transporte {
        Respuesta enviar(String cve) throws IOException, InterruptedException;
    }

    private final Transporte transporte;
    private final long intervaloMs;
    private final Map<String, ResultadoCve> cache = new LinkedHashMap<>();
    private long siguienteConsulta;

    private static class Compartido {
        private static final NvdCveClient CLIENT = new NvdCveClient();
    }

    public static NvdCveClient compartido() {
        return Compartido.CLIENT;
    }

    public NvdCveClient() {
        String apiKey = System.getenv().getOrDefault("VULNTRACK_NVD_API_KEY", "").strip();
        intervaloMs = apiKey.isEmpty() ? 6200 : 650;
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NEVER).build();
        transporte = cve -> {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(ENDPOINT + cve)).timeout(Duration.ofSeconds(20)).header("Accept", "application/json").header("User-Agent", "VulnTrack/1.0").GET();
            if (!apiKey.isEmpty()) builder.header("apiKey", apiKey);
            HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            return new Respuesta(response.statusCode(), response.body(), response.headers().firstValue("Retry-After").orElse(""));
        };
    }

    NvdCveClient(Transporte transporte) {
        this.transporte = transporte;
        intervaloMs = 0;
    }

    public static String validarCve(String valor) {
        String cve = valor == null ? "" : valor.strip().toUpperCase(Locale.ROOT);
        if (cve.length() > 40 || !cve.matches("CVE-[0-9]{4}-[0-9]{4,}"))
            throw new IllegalArgumentException("Escribe un CVE válido. Ejemplo: CVE-2024-3094.");
        return cve;
    }

    @Override
    public synchronized ResultadoCve consultar(String valor) throws IOException, InterruptedException {
        String cve = validarCve(valor);
        ResultadoCve previo = cache.get(cve);
        if (previo != null && previo.fechaConsulta().plus(TTL).isAfter(Instant.now())) return previo;
        for (int intento = 0; intento < 2; intento++) {
            long espera = siguienteConsulta - System.nanoTime();
            if (espera > 0) Thread.sleep(Duration.ofNanos(espera));
            siguienteConsulta = System.nanoTime() + Duration.ofMillis(intervaloMs).toNanos();
            Respuesta respuesta;
            try {
                respuesta = transporte.enviar(cve);
            } catch (HttpTimeoutException ex) {
                throw new IOException("NVD tardó demasiado. Puedes reintentar o registrar los datos manualmente.", ex);
            } catch (IOException ex) {
                throw new IOException("No se pudo conectar con NVD. Comprueba la conexión y vuelve a intentar.", ex);
            }
            if (respuesta.status() == 429 || respuesta.status() == 503) {
                long esperaMs = retryMs(respuesta.retryAfter());
                if (intento == 0 && esperaMs <= 10000) {
                    siguienteConsulta = Math.max(siguienteConsulta, System.nanoTime() + Duration.ofMillis(Math.max(intervaloMs, esperaMs)).toNanos());
                    continue;
                }
                throw new IOException("NVD está ocupado o limitó las consultas. Espera y vuelve a intentar.");
            }
            if (respuesta.status() == 403)
                throw new IOException("NVD rechazó la consulta. Revisa la API key o espera antes de reintentar.");
            if (respuesta.status() != 200 && respuesta.status() != 404)
                throw new IOException("NVD respondió HTTP " + respuesta.status() + ". Vuelve a intentar más tarde.");
            ResultadoCve resultado = respuesta.status() == 404 ? new ResultadoCve(cve, false, false, List.of(), List.of(), Instant.now()) : interpretar(cve, respuesta.body());
            if (cache.size() >= MAX_CACHE) cache.remove(cache.keySet().iterator().next());
            cache.put(cve, resultado);
            return resultado;
        }
        throw new IOException("NVD no está disponible.");
    }

    private static long retryMs(String valor) {
        if (valor == null || valor.isBlank()) return 1000;
        try {
            return Math.max(0, Math.min(3600, Long.parseLong(valor))) * 1000;
        } catch (NumberFormatException ex) {
            try {
                return Math.max(0, Duration.between(Instant.now(), ZonedDateTime.parse(valor, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()).toMillis());
            } catch (RuntimeException error) {
                return 1000;
            }
        }
    }

    static ResultadoCve interpretar(String esperado, String json) throws IOException {
        try {
            JsonObject raiz = JsonParser.parseString(json).getAsJsonObject();
            if (!raiz.has("vulnerabilities") || !raiz.get("vulnerabilities").isJsonArray())
                throw new IllegalArgumentException("Falta vulnerabilities");
            JsonArray registros = raiz.getAsJsonArray("vulnerabilities");
            Instant consulta = Instant.now();
            if (registros.isEmpty()) return new ResultadoCve(esperado, false, false, List.of(), List.of(), consulta);
            JsonObject cve = registros.get(0).getAsJsonObject().getAsJsonObject("cve");
            if (!esperado.equals(texto(cve, "id"))) throw new IllegalArgumentException("CVE diferente");
            boolean rechazado = "Rejected".equalsIgnoreCase(texto(cve, "vulnStatus"));
            Set<String> cwes = new LinkedHashSet<>();
            for (JsonElement w : arreglo(cve, "weaknesses")) {
                for (JsonElement d : arreglo(w.getAsJsonObject(), "description")) {
                    String codigo = texto(d.getAsJsonObject(), "value");
                    if (codigo.matches("CWE-[0-9]{1,10}")) cwes.add(codigo);
                }
            }
            List<EvaluacionCvss> evaluaciones = new ArrayList<>();
            JsonObject metrics = cve.has("metrics") && cve.get("metrics").isJsonObject() ? cve.getAsJsonObject("metrics") : new JsonObject();
            if (!rechazado) for (JsonElement e : arreglo(metrics, "cvssMetricV40")) {
                JsonObject metrica = e.getAsJsonObject();
                JsonObject datos = metrica.getAsJsonObject("cvssData");
                if (datos == null || !"4.0".equals(texto(datos, "version"))) continue;
                BigDecimal score = datos.get("baseScore").getAsBigDecimal();
                Severidad severidad = switch (texto(datos, "baseSeverity")) {
                    case "NONE" -> Severidad.INFORMATIVA;
                    case "LOW" -> Severidad.BAJA;
                    case "MEDIUM" -> Severidad.MEDIA;
                    case "HIGH" -> Severidad.ALTA;
                    case "CRITICAL" -> Severidad.CRITICA;
                    default -> throw new IllegalArgumentException("Severidad desconocida");
                };
                String vector = texto(datos, "vectorString"), fuente = texto(metrica, "source"), tipo = texto(metrica, "type");
                if (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(BigDecimal.TEN) > 0 || score.stripTrailingZeros().scale() > 1 || !vector.startsWith("CVSS:4.0/") || fuente.isBlank())
                    throw new IllegalArgumentException("Métrica 4.0 inválida");
                EvaluacionCvss evaluacion = new EvaluacionCvss(score, severidad, new CvssProcedencia("4.0", vector, fuente, tipo, consulta));
                if (!evaluaciones.contains(evaluacion)) evaluaciones.add(evaluacion);
            }
            return new ResultadoCve(esperado, true, rechazado, new ArrayList<>(cwes), evaluaciones, consulta);
        } catch (RuntimeException ex) {
            throw new IOException("NVD devolvió una respuesta inválida. Los datos manuales se conservan.", ex);
        }
    }

    private static String texto(JsonObject objeto, String nombre) {
        JsonElement valor = objeto.get(nombre);
        return valor == null || valor.isJsonNull() ? "" : valor.getAsString();
    }

    private static JsonArray arreglo(JsonObject objeto, String nombre) {
        JsonElement valor = objeto.get(nombre);
        return valor != null && valor.isJsonArray() ? valor.getAsJsonArray() : new JsonArray();
    }
}
