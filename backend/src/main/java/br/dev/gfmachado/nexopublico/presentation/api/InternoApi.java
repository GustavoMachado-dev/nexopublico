package br.dev.gfmachado.nexopublico.presentation.api;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import br.dev.gfmachado.nexopublico.presentation.response.IndiceResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

/** Chamadas do servidor do site (HTTP Basic, papel INTERNO). Fora da documentação pública. */
@Hidden
@RequestMapping("/interno")
public interface InternoApi {

    /**
     * @param ip        IP do visitante, como o servidor do site recebeu (só entra no hash do dia).
     * @param userAgent User-Agent do navegador (idem).
     * @param referer   Cabeçalho Referer, só quando aponta para outro site (só o host é gravado, ver OrigemVisita).
     * @param tipo      'pagina' (padrão) ou 'incorporado' (gráfico exibido em outro site).
     */
    record Visita(@Size(max = 64) String ip, @NotBlank @Size(max = 512) String userAgent, @Size(max = 2048) String referer,
                  @Pattern(regexp = "pagina|incorporado") String tipo) {}

    /**
     * @param tipo      'imagem', 'sitemap' ou 'feed'.
     * @param detalhe   Qual feed ('votacoes', 'deputado', 'tema'); ignorado nos demais tipos.
     * @param userAgent Do robô ou leitor que pediu o arquivo; só serve para deduzir a plataforma.
     */
    record Acesso(@NotBlank @Pattern(regexp = "imagem|sitemap|feed") String tipo, @Size(max = 40) String detalhe,
                  @Size(max = 512) String userAgent) {}

    /** Registra uma página vista; 204 sempre, para o site não depender da resposta. */
    @PostMapping("/visitas")
    ResponseEntity<Void> registrarVisita(@Valid @RequestBody Visita visita);

    /** Conta uma requisição de arquivo que não é página; 204 sempre, como as visitas. */
    @PostMapping("/acessos")
    ResponseEntity<Void> registrarAcesso(@Valid @RequestBody Acesso acesso);

    /** Tipos do índice do sitemap, com total de itens e data da carga mais recente. */
    @GetMapping("/indice")
    IndiceResponse.Resumo indice();

    /**
     * Uma página do índice de um tipo (10.000 itens, em ordem de id). Tipo desconhecido: 404. Página além do
     * total: lista vazia.
     */
    @GetMapping("/indice/{tipo}")
    IndiceResponse.Pagina indice(@PathVariable String tipo, @RequestParam(defaultValue = "1") @Min(1) @Max(1000) int pagina);
}
