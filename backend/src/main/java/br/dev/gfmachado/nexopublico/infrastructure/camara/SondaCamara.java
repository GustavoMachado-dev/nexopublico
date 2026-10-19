package br.dev.gfmachado.nexopublico.infrastructure.camara;

import br.dev.gfmachado.nexopublico.core.model.VerificacaoFonte;
import br.dev.gfmachado.nexopublico.core.model.VerificacaoFonte.Alvo;
import br.dev.gfmachado.nexopublico.core.port.SondaFontePorta;
import br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo.ArquivoProperties;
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
public class SondaCamara implements SondaFontePorta {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    static final String CAMINHO_API = "/legislaturas?itens=1&ordem=DESC&ordenarPor=id";
    static final String CAMINHO_ARQUIVO = "/frentes/csv/frentes.csv";

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private final String urlApi;
    private final String urlArquivo;
    private final JsonMapper json;

    public SondaCamara(CamaraProperties api, ArquivoProperties arquivos, JsonMapper json) {
        this.urlApi = api.baseUrl() + CAMINHO_API;
        this.urlArquivo = arquivos.urlBase() + CAMINHO_ARQUIVO;
        this.json = json;
    }

    @Override
    public VerificacaoFonte sondar(Alvo alvo) {
        OffsetDateTime agora = OffsetDateTime.now();
        long inicio = System.nanoTime();
        try {
            HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create(alvo == Alvo.API ? urlApi : urlArquivo)).timeout(TIMEOUT);
            if (alvo == Alvo.API) {
                HttpResponse<String> r = http.send(pedido.header("Accept", "application/json").GET().build(),
                        HttpResponse.BodyHandlers.ofString());
                int ms = milis(inicio);
                if (r.statusCode() != 200) return falha(alvo, agora, r.statusCode(), ms, "HTTP " + r.statusCode());
                String problema = problemaNoFormato(r.body());
                return problema == null
                        ? new VerificacaoFonte(alvo, agora, true, 200, ms, null, null)
                        : falha(alvo, agora, 200, ms, problema);
            }
            HttpResponse<Void> r = http.send(pedido.method("HEAD", HttpRequest.BodyPublishers.noBody()).build(),
                    HttpResponse.BodyHandlers.discarding());
            int ms = milis(inicio);
            if (r.statusCode() != 200) return falha(alvo, agora, r.statusCode(), ms, "HTTP " + r.statusCode());
            OffsetDateTime publicado = r.headers().firstValue("Last-Modified").map(SondaCamara::data).orElse(null);
            return new VerificacaoFonte(alvo, agora, true, 200, ms, publicado, null);
        } catch (HttpTimeoutException e) {
            return falha(alvo, agora, null, milis(inicio), "Sem resposta em " + TIMEOUT.toSeconds() + " s");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return falha(alvo, agora, null, milis(inicio), "Verificação interrompida");
        } catch (Exception e) {
            return falha(alvo, agora, null, milis(inicio), "Sem conexão: " + e.getClass().getSimpleName()
                    + (e.getMessage() == null ? "" : " (" + e.getMessage() + ")"));
        }
    }

    /** null se a resposta tem o formato esperado; senão, o que mudou. */
    String problemaNoFormato(String corpo) {
        JsonNode raiz;
        try {
            raiz = json.readTree(corpo);
        } catch (Exception e) {
            return "Resposta não é JSON";
        }
        JsonNode dados = raiz.path("dados");
        if (!dados.isArray() || dados.isEmpty()) return "Resposta sem a lista \"dados\"";
        JsonNode item = dados.get(0);
        if (!item.path("id").isNumber() || !item.path("dataInicio").isString()) {
            return "Item de \"dados\" sem os campos esperados (id, dataInicio)";
        }
        return null;
    }

    private static VerificacaoFonte falha(Alvo alvo, OffsetDateTime em, Integer status, int ms, String detalhe) {
        return new VerificacaoFonte(alvo, em, false, status, ms, null, detalhe);
    }

    private static int milis(long inicio) {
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
