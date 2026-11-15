package br.dev.gfmachado.nexopublico.infrastructure.chamber;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;

/**
 * Executa qualquer ClientRequestRaw contra a API da Câmara.
 * A URI é montada pelo ChamberQueryBuilder e o JSON é desserializado no ServerResponseRaw informado.
 *
 * Erros HTTP propagam como RestClientResponseException
 * (ex.: HttpClientErrorException.NotFound quando o {id} não existe).
 */
@Component
public class ChamberHttpClient {

    private final RestClient restClient;
    private final String     baseUrl;

    public ChamberHttpClient(RestClient chamberRestClient, ChamberProperties properties) {
        this.restClient = chamberRestClient;
        this.baseUrl    = properties.baseUrl();
    }

    public <R> R get(RequestRaw request, Class<R> responseType) {
        URI uri = ChamberQueryBuilder.toUri(baseUrl, request);
        return restClient.get()
                .uri(uri)
                .retrieve()
                .body(responseType);
    }
}
