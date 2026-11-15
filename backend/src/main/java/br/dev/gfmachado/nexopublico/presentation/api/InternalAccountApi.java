package br.dev.gfmachado.nexopublico.presentation.api;

import br.dev.gfmachado.nexopublico.presentation.response.AccountResponse;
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
public interface InternalAccountApi {

    /**
     * Os campos do perfil não têm @NotBlank: ProfilePolicy os confere com mensagens por campo.
     *
     * @param ip IP do visitante, como o site recebeu (só para os limites; não é gravado em claro).
     */
    record Registration(@NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 512) String senha,
                    @Size(max = 200) String nome, LocalDate nascimento, @Size(max = 4) String uf, @Size(max = 32) String perfil,
                    Boolean aceite, @Size(max = 64) String ip) {}

    /** @param aceite Aceite da versão vigente dos termos; exigido quando a conta ainda não a aceitou. */
    record Profile(@NotBlank @Size(max = 100) String sessao, @Size(max = 200) String nome, LocalDate nascimento,
                  @Size(max = 4) String uf, @Size(max = 32) String perfil, Boolean aceite) {}

    record ConfirmRegistration(@NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 12) String codigo,
                             @Size(max = 512) String userAgent) {}

    record SignIn(@NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 512) String senha, @Size(max = 64) String ip,
                   @Size(max = 512) String userAgent) {}

    record Session(@NotBlank @Size(max = 100) String sessao) {}

    record SignOut(@NotBlank @Size(max = 100) String sessao, boolean todas) {}

    record EndSession(@NotBlank @Size(max = 100) String sessao, @NotBlank @Size(max = 32) String id) {}

    record Recovery(@NotBlank @Size(max = 254) String email, @Size(max = 64) String ip) {}

    record ConfirmRecovery(@NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 12) String codigo,
                                @NotBlank @Size(max = 512) String novaSenha) {}

    record EmailChange(@NotBlank @Size(max = 100) String sessao, @NotBlank @Size(max = 512) String senha,
                      @NotBlank @Size(max = 254) String novoEmail, @Size(max = 64) String ip) {}

    record AccountDeletion(@NotBlank @Size(max = 100) String sessao, @NotBlank @Size(max = 512) String senha, @Size(max = 64) String ip) {}

    record Code(@NotBlank @Size(max = 100) String sessao, @NotBlank @Size(max = 12) String codigo) {}

    /** @param tipo DEPUTADO, PROPOSICAO, TEMA ou PLENARIO. @param alvo Id da Câmara; vazio no Plenário. */
    record Item(@NotBlank @Size(max = 100) String sessao, @Size(max = 16) String tipo, @Size(max = 16) String alvo) {}

    /** @param frequencia DIARIA, SEMANAL ou NENHUMA. */
    record Frequency(@NotBlank @Size(max = 100) String sessao, @Size(max = 16) String frequencia) {}

    /** Link de descadastro do e-mail de alertas, sem sessão. */
    record Unsubscribe(long usuario, @NotBlank @Size(max = 64) String token) {}

    /** @param fonte Endereço na API dos dados enviados ao modelo. @param carga Data da carga desses dados. */
    record DataSlice(@NotBlank @Size(max = 300) String fonte, @Size(max = 40) String carga) {}

    /**
     * Relatório gerado no navegador, para salvar. Não traz a chave de API nem os dados enviados ao modelo, só a
     * origem deles.
     */
    record NewReport(@NotBlank @Size(max = 100) String sessao, @Size(max = 200) String titulo, @Size(max = 8000) String pedido,
                         @Size(max = 20) List<@Valid DataSlice> recortes, @Size(max = 64) String modelo, @Size(max = 16) String esforco,
                         @Size(max = 40) String versaoSistema, @Size(max = 400_000) String texto, java.util.Map<String, Long> uso) {}

    record NewApiKey(@NotBlank @Size(max = 100) String sessao, @Size(max = 100) String nome) {}

    record KeyId(@NotBlank @Size(max = 100) String sessao, long id) {}

    record ReportId(@NotBlank @Size(max = 100) String sessao, long id) {}

    @PostMapping("/cadastro")
    ResponseEntity<Void> cadastro(@Valid @RequestBody Registration c);

    @PostMapping("/cadastro/confirmar")
    AccountResponse.OpenSession confirmarCadastro(@Valid @RequestBody ConfirmRegistration c);

    @PostMapping("/entrada")
    AccountResponse.OpenSession entrada(@Valid @RequestBody SignIn e);

    /** Usuário da sessão; 401 se ela não existe ou expirou. */
    @PostMapping("/sessao")
    AccountResponse.User sessao(@Valid @RequestBody Session s);

    /** Troca o perfil da conta da sessão. */
    @PostMapping("/perfil")
    ResponseEntity<Void> perfil(@Valid @RequestBody Profile p);

    @PostMapping("/sair")
    ResponseEntity<Void> sair(@Valid @RequestBody SignOut s);

    @PostMapping("/sessoes")
    List<AccountResponse.ListedSession> sessoes(@Valid @RequestBody Session s);

    @PostMapping("/sessoes/encerrar")
    ResponseEntity<Void> encerrarSessao(@Valid @RequestBody EndSession e);

    @PostMapping("/senha/recuperar")
    ResponseEntity<Void> recuperarSenha(@Valid @RequestBody Recovery r);

    @PostMapping("/senha/recuperar/confirmar")
    ResponseEntity<Void> confirmarRecuperacao(@Valid @RequestBody ConfirmRecovery c);

    @PostMapping("/email/trocar")
    ResponseEntity<Void> trocarEmail(@Valid @RequestBody EmailChange t);

    @PostMapping("/email/trocar/confirmar")
    ResponseEntity<Void> confirmarTrocaEmail(@Valid @RequestBody Code c);

    @PostMapping("/excluir")
    ResponseEntity<Void> excluir(@Valid @RequestBody AccountDeletion e);

    @PostMapping("/excluir/confirmar")
    ResponseEntity<Void> confirmarExclusao(@Valid @RequestBody Code c);

    /** Itens seguidos e a frequência dos alertas. */
    @PostMapping("/seguimentos")
    AccountResponse.Following seguimentos(@Valid @RequestBody Session s);

    @PostMapping("/seguir")
    ResponseEntity<Void> seguir(@Valid @RequestBody Item i);

    @PostMapping("/deixar-de-seguir")
    ResponseEntity<Void> deixarDeSeguir(@Valid @RequestBody Item i);

    @PostMapping("/frequencia")
    ResponseEntity<Void> frequencia(@Valid @RequestBody Frequency f);

    /** Desliga os alertas da conta do link; 400 se o link não confere. */
    @PostMapping("/descadastro")
    ResponseEntity<Void> descadastro(@Valid @RequestBody Unsubscribe d);

    /** Relatórios salvos, sem o texto. */
    @PostMapping("/relatorios")
    List<AccountResponse.ReportSummary> relatorios(@Valid @RequestBody Session s);

    @PostMapping("/relatorios/salvar")
    AccountResponse.ReportSummary salvarRelatorio(@Valid @RequestBody NewReport r);

    @PostMapping("/relatorios/abrir")
    AccountResponse.SavedReport abrirRelatorio(@Valid @RequestBody ReportId r);

    @PostMapping("/relatorios/excluir")
    ResponseEntity<Void> excluirRelatorio(@Valid @RequestBody ReportId r);

    /** Chaves de API ativas, sem o segredo. */
    @PostMapping("/chaves")
    List<AccountResponse.ApiKey> chaves(@Valid @RequestBody Session s);

    /** Cria uma chave; a resposta traz a chave inteira, que não poderá ser vista de novo. */
    @PostMapping("/chaves/criar")
    AccountResponse.CreatedKey criarChave(@Valid @RequestBody NewApiKey c);

    @PostMapping("/chaves/revogar")
    ResponseEntity<Void> revogarChave(@Valid @RequestBody KeyId c);

    @PostMapping("/uso")
    AccountResponse.AccountUsage uso(@Valid @RequestBody Session s);

    /** Todos os dados pessoais da conta, em JSON (LGPD). */
    @PostMapping("/exportar")
    AccountResponse.Data exportar(@Valid @RequestBody Session s);
}
