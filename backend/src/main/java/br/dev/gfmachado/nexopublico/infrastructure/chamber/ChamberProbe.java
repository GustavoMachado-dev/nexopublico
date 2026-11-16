package br.dev.gfmachado.nexopublico.infrastructure.chamber;

import br.dev.gfmachado.nexopublico.core.model.SourceCheck;
import br.dev.gfmachado.nexopublico.core.model.SourceCheck.Target;
import br.dev.gfmachado.nexopublico.core.port.SourceProbePort;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.FileProperties;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Lightweight calls to check whether the Chamber responds in the expected format:
 *   API:   the most recent legislative term (one item); checks that "dados" carries id and dataInicio
 *   FILES: HEAD of the parliamentary fronts file (small and always present); Last-Modified tells when the
 *          Chamber last published the files
 * Short timeouts: a slow Chamber must not hold up the routine.
 */
@Component
public class ChamberProbe implements SourceProbePort {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    static final String API_PATH = "/legislaturas?itens=1&ordem=DESC&ordenarPor=id";
    static final String FILE_PATH = "/frentes/csv/frentes.csv";

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private final String apiUrl;
    private final String fileUrl;
    private final JsonMapper json;

    public ChamberProbe(ChamberProperties api, FileProperties files, JsonMapper json) {
        this.apiUrl = api.baseUrl() + API_PATH;
        this.fileUrl = files.urlBase() + FILE_PATH;
        this.json = json;
    }

    @Override
    public SourceCheck runProbe(Target target) {
        OffsetDateTime now = OffsetDateTime.now();
        long start = System.nanoTime();
        try {
            HttpRequest.Builder input = HttpRequest.newBuilder(URI.create(target == Target.API ? apiUrl : fileUrl)).timeout(TIMEOUT);
            if (target == Target.API) {
                HttpResponse<String> r = http.send(input.header("Accept", "application/json").GET().build(),
                        HttpResponse.BodyHandlers.ofString());
                int ms = millis(start);
                if (r.statusCode() != 200) return failure(target, now, r.statusCode(), ms, "HTTP " + r.statusCode());
                String problem = formatProblem(r.body());
                return problem == null
                        ? new SourceCheck(target, now, true, 200, ms, null, null)
                        : failure(target, now, 200, ms, problem);
            }
            HttpResponse<Void> r = http.send(input.method("HEAD", HttpRequest.BodyPublishers.noBody()).build(),
                    HttpResponse.BodyHandlers.discarding());
            int ms = millis(start);
            if (r.statusCode() != 200) return failure(target, now, r.statusCode(), ms, "HTTP " + r.statusCode());
            OffsetDateTime published = r.headers().firstValue("Last-Modified").map(ChamberProbe::date).orElse(null);
            return new SourceCheck(target, now, true, 200, ms, published, null);
        } catch (HttpTimeoutException e) {
            return failure(target, now, null, millis(start), "Sem resposta em " + TIMEOUT.toSeconds() + " s");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return failure(target, now, null, millis(start), "Verificação interrompida");
        } catch (Exception e) {
            return failure(target, now, null, millis(start), "Sem conexão: " + e.getClass().getSimpleName()
                    + (e.getMessage() == null ? "" : " (" + e.getMessage() + ")"));
        }
    }

    /** null if the response has the expected format; otherwise, what changed. */
    String formatProblem(String body) {
        JsonNode root;
        try {
            root = json.readTree(body);
        } catch (Exception e) {
            return "Resposta não é JSON";
        }
        JsonNode data = root.path("dados");
        if (!data.isArray() || data.isEmpty()) return "Resposta sem a lista \"dados\"";
        JsonNode item = data.get(0);
        if (!item.path("id").isNumber() || !item.path("dataInicio").isString()) {
            return "Item de \"dados\" sem os campos esperados (id, dataInicio)";
        }
        return null;
    }

    private static SourceCheck failure(Target target, OffsetDateTime at, Integer status, int ms, String detail) {
        return new SourceCheck(target, at, false, status, ms, null, detail);
    }

    private static int millis(long start) {
        return (int) ((System.nanoTime() - start) / 1_000_000);
    }

    private static OffsetDateTime date(String value) {
        try {
            return ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toOffsetDateTime();
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
