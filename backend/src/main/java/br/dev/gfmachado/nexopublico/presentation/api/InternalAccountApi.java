package br.dev.gfmachado.nexopublico.presentation.api;

import com.fasterxml.jackson.annotation.JsonProperty;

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
    record Registration(@NotBlank @Size(max = 254) String email, @JsonProperty("senha") @NotBlank @Size(max = 512) String password,
                    @JsonProperty("nome") @Size(max = 200) String name, @JsonProperty("nascimento") LocalDate birth, @JsonProperty("uf") @Size(max = 4) String stateCode, @JsonProperty("perfil") @Size(max = 32) String profile,
                    @JsonProperty("aceite") Boolean acceptance, @Size(max = 64) String ip) {}

    /** @param acceptance Aceite da versão vigente dos termos; exigido quando a conta ainda não a aceitou. */
    record Profile(@JsonProperty("sessao") @NotBlank @Size(max = 100) String session, @JsonProperty("nome") @Size(max = 200) String name, @JsonProperty("nascimento") LocalDate birth,
                  @JsonProperty("uf") @Size(max = 4) String stateCode, @JsonProperty("perfil") @Size(max = 32) String profile, @JsonProperty("aceite") Boolean acceptance) {}

    record ConfirmRegistration(@NotBlank @Size(max = 254) String email, @JsonProperty("codigo") @NotBlank @Size(max = 12) String code,
                             @Size(max = 512) String userAgent) {}

    record SignIn(@NotBlank @Size(max = 254) String email, @JsonProperty("senha") @NotBlank @Size(max = 512) String password, @Size(max = 64) String ip,
                   @Size(max = 512) String userAgent) {}

    record Session(@JsonProperty("sessao") @NotBlank @Size(max = 100) String session) {}

    record SignOut(@JsonProperty("sessao") @NotBlank @Size(max = 100) String session, @JsonProperty("todas") boolean everyOne) {}

    record EndSession(@JsonProperty("sessao") @NotBlank @Size(max = 100) String session, @NotBlank @Size(max = 32) String id) {}

    record Recovery(@NotBlank @Size(max = 254) String email, @Size(max = 64) String ip) {}

    record ConfirmRecovery(@NotBlank @Size(max = 254) String email, @JsonProperty("codigo") @NotBlank @Size(max = 12) String code,
                                @JsonProperty("novaSenha") @NotBlank @Size(max = 512) String newPasswordValue) {}

    record EmailChange(@JsonProperty("sessao") @NotBlank @Size(max = 100) String session, @JsonProperty("senha") @NotBlank @Size(max = 512) String password,
                      @JsonProperty("novoEmail") @NotBlank @Size(max = 254) String newEmail, @Size(max = 64) String ip) {}

    record AccountDeletion(@JsonProperty("sessao") @NotBlank @Size(max = 100) String session, @JsonProperty("senha") @NotBlank @Size(max = 512) String password, @Size(max = 64) String ip) {}

    record Code(@JsonProperty("sessao") @NotBlank @Size(max = 100) String session, @JsonProperty("codigo") @NotBlank @Size(max = 12) String code) {}

    /** @param kind DEPUTADO, PROPOSICAO, TEMA ou PLENARIO. @param target Id da Câmara; vazio no Plenário. */
    record Item(@JsonProperty("sessao") @NotBlank @Size(max = 100) String session, @JsonProperty("tipo") @Size(max = 16) String kind, @JsonProperty("alvo") @Size(max = 16) String target) {}

    /** @param frequency DIARIA, SEMANAL ou NENHUMA. */
    record Frequency(@JsonProperty("sessao") @NotBlank @Size(max = 100) String session, @JsonProperty("frequencia") @Size(max = 16) String frequency) {}

    /** Link de descadastro do e-mail de alertas, sem sessão. */
    record Unsubscribe(@JsonProperty("usuario") long user, @NotBlank @Size(max = 64) String token) {}

    /** @param source Endereço na API dos dados enviados ao modelo. @param load Data da carga desses dados. */
    record DataSlice(@JsonProperty("fonte") @NotBlank @Size(max = 300) String source, @JsonProperty("carga") @Size(max = 40) String load) {}

    /**
     * Relatório gerado no navegador, para salvar. Não traz a chave de API nem os dados enviados ao modelo, só a
     * origem deles.
     */
    record NewReport(@JsonProperty("sessao") @NotBlank @Size(max = 100) String session, @JsonProperty("titulo") @Size(max = 200) String title, @JsonProperty("pedido") @Size(max = 8000) String input,
                         @JsonProperty("recortes") @Size(max = 20) List<@Valid DataSlice> slices, @JsonProperty("modelo") @Size(max = 64) String model, @JsonProperty("esforco") @Size(max = 16) String effort,
                         @JsonProperty("versaoSistema") @Size(max = 40) String systemVersion, @JsonProperty("texto") @Size(max = 400_000) String text, @JsonProperty("uso") java.util.Map<String, Long> usage) {}

    record NewApiKey(@JsonProperty("sessao") @NotBlank @Size(max = 100) String session, @JsonProperty("nome") @Size(max = 100) String name) {}

    record KeyId(@JsonProperty("sessao") @NotBlank @Size(max = 100) String session, long id) {}

    record ReportId(@JsonProperty("sessao") @NotBlank @Size(max = 100) String session, long id) {}

    @PostMapping("/cadastro")
    ResponseEntity<Void> registration(@Valid @RequestBody Registration c);

    @PostMapping("/cadastro/confirmar")
    AccountResponse.OpenSession confirmRegistration(@Valid @RequestBody ConfirmRegistration c);

    @PostMapping("/entrada")
    AccountResponse.OpenSession entry(@Valid @RequestBody SignIn e);

    /** Usuário da sessão; 401 se ela não existe ou expirou. */
    @PostMapping("/sessao")
    AccountResponse.User session(@Valid @RequestBody Session s);

    /** Troca o perfil da conta da sessão. */
    @PostMapping("/perfil")
    ResponseEntity<Void> profile(@Valid @RequestBody Profile p);

    @PostMapping("/sair")
    ResponseEntity<Void> signOut(@Valid @RequestBody SignOut s);

    @PostMapping("/sessoes")
    List<AccountResponse.ListedSession> sessions(@Valid @RequestBody Session s);

    @PostMapping("/sessoes/encerrar")
    ResponseEntity<Void> endSession(@Valid @RequestBody EndSession e);

    @PostMapping("/senha/recuperar")
    ResponseEntity<Void> recoverPassword(@Valid @RequestBody Recovery r);

    @PostMapping("/senha/recuperar/confirmar")
    ResponseEntity<Void> confirmRecovery(@Valid @RequestBody ConfirmRecovery c);

    @PostMapping("/email/trocar")
    ResponseEntity<Void> changeEmail(@Valid @RequestBody EmailChange t);

    @PostMapping("/email/trocar/confirmar")
    ResponseEntity<Void> confirmEmailChange(@Valid @RequestBody Code c);

    @PostMapping("/excluir")
    ResponseEntity<Void> remove(@Valid @RequestBody AccountDeletion e);

    @PostMapping("/excluir/confirmar")
    ResponseEntity<Void> confirmDeletion(@Valid @RequestBody Code c);

    /** Itens seguidos e a frequência dos alertas. */
    @PostMapping("/seguimentos")
    AccountResponse.Following follows(@Valid @RequestBody Session s);

    @PostMapping("/seguir")
    ResponseEntity<Void> follow(@Valid @RequestBody Item i);

    @PostMapping("/deixar-de-seguir")
    ResponseEntity<Void> unfollow(@Valid @RequestBody Item i);

    @PostMapping("/frequencia")
    ResponseEntity<Void> frequency(@Valid @RequestBody Frequency f);

    /** Desliga os alertas da conta do link; 400 se o link não confere. */
    @PostMapping("/descadastro")
    ResponseEntity<Void> unsubscription(@Valid @RequestBody Unsubscribe d);

    /** Relatórios salvos, sem o texto. */
    @PostMapping("/relatorios")
    List<AccountResponse.ReportSummary> reports(@Valid @RequestBody Session s);

    @PostMapping("/relatorios/salvar")
    AccountResponse.ReportSummary saveReport(@Valid @RequestBody NewReport r);

    @PostMapping("/relatorios/abrir")
    AccountResponse.SavedReport openReport(@Valid @RequestBody ReportId r);

    @PostMapping("/relatorios/excluir")
    ResponseEntity<Void> deleteReport(@Valid @RequestBody ReportId r);

    /** Chaves de API ativas, sem o segredo. */
    @PostMapping("/chaves")
    List<AccountResponse.ApiKey> keys(@Valid @RequestBody Session s);

    /** Cria uma chave; a resposta traz a chave inteira, que não poderá ser vista de novo. */
    @PostMapping("/chaves/criar")
    AccountResponse.CreatedKey createKey(@Valid @RequestBody NewApiKey c);

    @PostMapping("/chaves/revogar")
    ResponseEntity<Void> revokeKey(@Valid @RequestBody KeyId c);

    @PostMapping("/uso")
    AccountResponse.AccountUsage usage(@Valid @RequestBody Session s);

    /** Todos os dados pessoais da conta, em JSON (LGPD). */
    @PostMapping("/exportar")
    AccountResponse.Data export(@Valid @RequestBody Session s);
}
