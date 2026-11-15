package br.dev.gfmachado.nexopublico.presentation.api;

import br.dev.gfmachado.nexopublico.presentation.response.ContaResponse;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

import java.time.LocalDate;
import java.util.List;

/**
 * Contas de usuário, chamadas pelo servidor do site (HTTP Basic, papel INTERNO); fora da documentação pública e
 * fora de /api, que segue só leitura. O site guarda o token da sessão num cookie e o repassa aqui.
 *
 * Respostas sem dados que revelem se um e-mail tem conta: cadastro e recuperação respondem 202 nos dois casos.
 * Só existem com nexopublico.contas.habilitado=true (NEXO_CONTAS).
 */
@Hidden
@RequestMapping("/interno/conta")
public interface ContaInternaApi {

    /**
     * Os campos do perfil não têm @NotBlank: PoliticaPerfil os confere com mensagens por campo.
     *
     * @param ip IP do visitante, como o site recebeu (só para os limites; não é gravado em claro).
     */
    record Cadastro(@NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 512) String senha,
                    @Size(max = 200) String nome, LocalDate nascimento, @Size(max = 4) String uf, @Size(max = 32) String perfil,
                    Boolean aceite, @Size(max = 64) String ip) {}

    /** @param aceite Aceite da versão vigente dos termos; exigido quando a conta ainda não a aceitou. */
    record Perfil(@NotBlank @Size(max = 100) String sessao, @Size(max = 200) String nome, LocalDate nascimento,
                  @Size(max = 4) String uf, @Size(max = 32) String perfil, Boolean aceite) {}

    record ConfirmarCadastro(@NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 12) String codigo,
                             @Size(max = 512) String userAgent) {}

    record Entrada(@NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 512) String senha, @Size(max = 64) String ip,
                   @Size(max = 512) String userAgent) {}

    record Sessao(@NotBlank @Size(max = 100) String sessao) {}

    record Sair(@NotBlank @Size(max = 100) String sessao, boolean todas) {}

    record EncerrarSessao(@NotBlank @Size(max = 100) String sessao, @NotBlank @Size(max = 32) String id) {}

    record Recuperacao(@NotBlank @Size(max = 254) String email, @Size(max = 64) String ip) {}

    record ConfirmarRecuperacao(@NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 12) String codigo,
                                @NotBlank @Size(max = 512) String novaSenha) {}

    record TrocaEmail(@NotBlank @Size(max = 100) String sessao, @NotBlank @Size(max = 512) String senha,
                      @NotBlank @Size(max = 254) String novoEmail, @Size(max = 64) String ip) {}

    record Exclusao(@NotBlank @Size(max = 100) String sessao, @NotBlank @Size(max = 512) String senha, @Size(max = 64) String ip) {}

    record Codigo(@NotBlank @Size(max = 100) String sessao, @NotBlank @Size(max = 12) String codigo) {}

    /** @param tipo DEPUTADO, PROPOSICAO, TEMA ou PLENARIO. @param alvo Id da Câmara; vazio no Plenário. */
    record Item(@NotBlank @Size(max = 100) String sessao, @Size(max = 16) String tipo, @Size(max = 16) String alvo) {}

    /** @param frequencia DIARIA, SEMANAL ou NENHUMA. */
    record Frequencia(@NotBlank @Size(max = 100) String sessao, @Size(max = 16) String frequencia) {}

    /** Link de descadastro do e-mail de alertas, sem sessão. */
    record Descadastro(long usuario, @NotBlank @Size(max = 64) String token) {}

    /** @param fonte Endereço na API dos dados enviados ao modelo. @param carga Data da carga desses dados. */
    record Recorte(@NotBlank @Size(max = 300) String fonte, @Size(max = 40) String carga) {}

    /**
     * Relatório gerado no navegador, para salvar. Não traz a chave de API nem os dados enviados ao modelo, só a
     * origem deles.
     */
    record NovoRelatorio(@NotBlank @Size(max = 100) String sessao, @Size(max = 200) String titulo, @Size(max = 8000) String pedido,
                         @Size(max = 20) List<@Valid Recorte> recortes, @Size(max = 64) String modelo, @Size(max = 16) String esforco,
                         @Size(max = 40) String versaoSistema, @Size(max = 400_000) String texto, java.util.Map<String, Long> uso) {}

    record NovaChave(@NotBlank @Size(max = 100) String sessao, @Size(max = 100) String nome) {}

    record ChaveId(@NotBlank @Size(max = 100) String sessao, long id) {}

    record RelatorioId(@NotBlank @Size(max = 100) String sessao, long id) {}

    @PostMapping("/cadastro")
    ResponseEntity<Void> cadastro(@Valid @RequestBody Cadastro c);

    @PostMapping("/cadastro/confirmar")
    ContaResponse.SessaoAberta confirmarCadastro(@Valid @RequestBody ConfirmarCadastro c);

    @PostMapping("/entrada")
    ContaResponse.SessaoAberta entrada(@Valid @RequestBody Entrada e);

    /** Usuário da sessão; 401 se ela não existe ou expirou. */
    @PostMapping("/sessao")
    ContaResponse.Usuario sessao(@Valid @RequestBody Sessao s);

    /** Troca o perfil da conta da sessão. */
    @PostMapping("/perfil")
    ResponseEntity<Void> perfil(@Valid @RequestBody Perfil p);

    @PostMapping("/sair")
    ResponseEntity<Void> sair(@Valid @RequestBody Sair s);

    @PostMapping("/sessoes")
    List<ContaResponse.SessaoListada> sessoes(@Valid @RequestBody Sessao s);

    @PostMapping("/sessoes/encerrar")
    ResponseEntity<Void> encerrarSessao(@Valid @RequestBody EncerrarSessao e);

    @PostMapping("/senha/recuperar")
    ResponseEntity<Void> recuperarSenha(@Valid @RequestBody Recuperacao r);

    @PostMapping("/senha/recuperar/confirmar")
    ResponseEntity<Void> confirmarRecuperacao(@Valid @RequestBody ConfirmarRecuperacao c);

    @PostMapping("/email/trocar")
    ResponseEntity<Void> trocarEmail(@Valid @RequestBody TrocaEmail t);

    @PostMapping("/email/trocar/confirmar")
    ResponseEntity<Void> confirmarTrocaEmail(@Valid @RequestBody Codigo c);

    @PostMapping("/excluir")
    ResponseEntity<Void> excluir(@Valid @RequestBody Exclusao e);

    @PostMapping("/excluir/confirmar")
    ResponseEntity<Void> confirmarExclusao(@Valid @RequestBody Codigo c);

    /** Itens seguidos e a frequência dos alertas. */
    @PostMapping("/seguimentos")
    ContaResponse.Seguindo seguimentos(@Valid @RequestBody Sessao s);

    @PostMapping("/seguir")
    ResponseEntity<Void> seguir(@Valid @RequestBody Item i);

    @PostMapping("/deixar-de-seguir")
    ResponseEntity<Void> deixarDeSeguir(@Valid @RequestBody Item i);

    @PostMapping("/frequencia")
    ResponseEntity<Void> frequencia(@Valid @RequestBody Frequencia f);

    /** Desliga os alertas da conta do link; 400 se o link não confere. */
    @PostMapping("/descadastro")
    ResponseEntity<Void> descadastro(@Valid @RequestBody Descadastro d);

    /** Relatórios salvos, sem o texto. */
    @PostMapping("/relatorios")
    List<ContaResponse.RelatorioResumo> relatorios(@Valid @RequestBody Sessao s);

    @PostMapping("/relatorios/salvar")
    ContaResponse.RelatorioResumo salvarRelatorio(@Valid @RequestBody NovoRelatorio r);

    @PostMapping("/relatorios/abrir")
    ContaResponse.RelatorioSalvo abrirRelatorio(@Valid @RequestBody RelatorioId r);

    @PostMapping("/relatorios/excluir")
    ResponseEntity<Void> excluirRelatorio(@Valid @RequestBody RelatorioId r);

    /** Chaves de API ativas, sem o segredo. */
    @PostMapping("/chaves")
    List<ContaResponse.ChaveApi> chaves(@Valid @RequestBody Sessao s);

    /** Cria uma chave; a resposta traz a chave inteira, que não poderá ser vista de novo. */
    @PostMapping("/chaves/criar")
    ContaResponse.ChaveCriada criarChave(@Valid @RequestBody NovaChave c);

    @PostMapping("/chaves/revogar")
    ResponseEntity<Void> revogarChave(@Valid @RequestBody ChaveId c);

    @PostMapping("/uso")
    ContaResponse.UsoConta uso(@Valid @RequestBody Sessao s);

    /** Todos os dados pessoais da conta, em JSON (LGPD). */
    @PostMapping("/exportar")
    ContaResponse.Dados exportar(@Valid @RequestBody Sessao s);
}
