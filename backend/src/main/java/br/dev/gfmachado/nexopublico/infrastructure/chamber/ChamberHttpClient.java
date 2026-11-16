package br.dev.gfmachado.nexopublico.infrastructure.chamber;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.CamaraRaw.RequestRaw;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;

/**
 * Executes any ClientRequestRaw against the Chamber API.
 * The URI is built by ChamberQueryBuilder and the JSON is deserialized into the given ServerResponseRaw.
 *
 * HTTP errors propagate as RestClientResponseException
 * (e.g. HttpClientErrorException.NotFound when the {id} does not exist).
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
