package br.dev.gfmachado.nexopublico.presentation.api;

import com.fasterxml.jackson.annotation.JsonProperty;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import br.dev.gfmachado.nexopublico.presentation.response.IndexResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

/** Calls from the site's server (HTTP Basic, INTERNO role). Left out of the public documentation. */
@Hidden
@RequestMapping("/interno")
public interface InternalApi {

    /**
     * @param ip        Visitor IP, as received by the site's server (only goes into the daily hash).
     * @param userAgent Browser User-Agent (same).
     * @param referer   Referer header, only when it points to another site (only the host is stored, see VisitOrigin).
     * @param kind      'pagina' (default) or 'incorporado' (chart embedded in another site).
     */
    record Visit(@Size(max = 64) String ip, @NotBlank @Size(max = 512) String userAgent, @Size(max = 2048) String referer,
                  @JsonProperty("tipo") @Pattern(regexp = "pagina|incorporado") String kind) {}

    /**
     * @param kind      'imagem', 'sitemap' or 'feed'.
     * @param detail    Which feed ('votacoes', 'deputado', 'tema'); ignored for the other kinds.
     * @param userAgent Of the bot or reader that requested the file; only used to infer the platform.
     */
    record Access(@JsonProperty("tipo") @NotBlank @Pattern(regexp = "imagem|sitemap|feed") String kind, @JsonProperty("detalhe") @Size(max = 40) String detail,
                  @Size(max = 512) String userAgent) {}

    /** Records a page view; always 204, so the site does not depend on the response. */
    @PostMapping("/visitas")
    ResponseEntity<Void> recordVisit(@Valid @RequestBody Visit visit);

    /** Counts a request for a file that is not a page; always 204, like the visits. */
    @PostMapping("/acessos")
    ResponseEntity<Void> recordAccess(@Valid @RequestBody Access access);

    /** Sitemap index kinds, with total items and date of the most recent data load. */
    @GetMapping("/indice")
    IndexResponse.Summary index();

    /**
     * One page of a kind's index (10,000 items, in id order). Unknown kind: 404. Page beyond the total: empty
     * list.
     */
    @GetMapping("/indice/{tipo}")
    IndexResponse.Page index(@PathVariable("tipo") String kind, @RequestParam(name = "pagina", defaultValue = "1") @Min(1) @Max(1000) int page);
}
