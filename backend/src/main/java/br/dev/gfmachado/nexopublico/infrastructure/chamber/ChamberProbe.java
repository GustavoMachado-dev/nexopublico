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
 * Chamadas leves para saber se a Câmara responde no formato esperado:
 *   API:      a legislatura mais recente (um item); confere que "dados" traz id e dataInicio
 *   ARQUIVOS: HEAD do arquivo de frentes (pequeno e sempre presente); o Last-Modified diz quando a Câmara
 *             publicou os arquivos pela última vez
 * Timeouts curtos: uma Câmara lenta não pode prender a rotina.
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

    public ChamberProbe(ChamberProperties api, FileProperties arquivos, JsonMapper json) {
        this.apiUrl = api.baseUrl() + API_PATH;
        this.fileUrl = arquivos.urlBase() + FILE_PATH;
        this.json = json;
    }

    @Override
    public SourceCheck runProbe(Target alvo) {
        OffsetDateTime now = OffsetDateTime.now();
        long inicio = System.nanoTime();
        try {
            HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create(alvo == Target.API ? apiUrl : fileUrl)).timeout(TIMEOUT);
            if (alvo == Target.API) {
                HttpResponse<String> r = http.send(pedido.header("Accept", "application/json").GET().build(),
                        HttpResponse.BodyHandlers.ofString());
                int ms = millis(inicio);
                if (r.statusCode() != 200) return failure(alvo, now, r.statusCode(), ms, "HTTP " + r.statusCode());
                String problem = formatProblem(r.body());
                return problem == null
                        ? new SourceCheck(alvo, now, true, 200, ms, null, null)
                        : failure(alvo, now, 200, ms, problem);
            }
            HttpResponse<Void> r = http.send(pedido.method("HEAD", HttpRequest.BodyPublishers.noBody()).build(),
                    HttpResponse.BodyHandlers.discarding());
            int ms = millis(inicio);
            if (r.statusCode() != 200) return failure(alvo, now, r.statusCode(), ms, "HTTP " + r.statusCode());
            OffsetDateTime published = r.headers().firstValue("Last-Modified").map(ChamberProbe::data).orElse(null);
            return new SourceCheck(alvo, now, true, 200, ms, published, null);
        } catch (HttpTimeoutException e) {
            return failure(alvo, now, null, millis(inicio), "Sem resposta em " + TIMEOUT.toSeconds() + " s");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return failure(alvo, now, null, millis(inicio), "Verificação interrompida");
        } catch (Exception e) {
            return failure(alvo, now, null, millis(inicio), "Sem conexão: " + e.getClass().getSimpleName()
                    + (e.getMessage() == null ? "" : " (" + e.getMessage() + ")"));
        }
    }

    /** null se a resposta tem o formato esperado; senão, o que mudou. */
    String formatProblem(String body) {
        JsonNode root;
        try {
            root = json.readTree(body);
        } catch (Exception e) {
            return "Resposta não é JSON";
        }
        JsonNode dados = root.path("dados");
        if (!dados.isArray() || dados.isEmpty()) return "Resposta sem a lista \"dados\"";
        JsonNode item = dados.get(0);
        if (!item.path("id").isNumber() || !item.path("dataInicio").isString()) {
            return "Item de \"dados\" sem os campos esperados (id, dataInicio)";
        }
        return null;
    }

    private static SourceCheck failure(Target alvo, OffsetDateTime at, Integer status, int ms, String detalhe) {
        return new SourceCheck(alvo, at, false, status, ms, null, detalhe);
    }

    private static int millis(long inicio) {
        return (int) ((System.nanoTime() - inicio) / 1_000_000);
    }

    private static OffsetDateTime data(String valor) {
        try {
            return ZonedDateTime.parse(valor, DateTimeFormatter.RFC_1123_DATE_TIME).toOffsetDateTime();
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
