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
 * User accounts, called by the site's server (HTTP Basic, INTERNO role); left out of the public documentation and
 * out of /api, which stays read-only. The site keeps the session token in a cookie and forwards it here.
 *
 * Responses carry no data revealing whether an e-mail has an account: registration and recovery answer 202 in both
 * cases. They only exist with nexopublico.contas.habilitado=true (NEXO_CONTAS).
 */
@Hidden
@RequestMapping("/interno/conta")
public interface InternalAccountApi {

    /**
     * The profile fields have no @NotBlank: ProfilePolicy checks them with per-field messages.
     *
     * @param ip Visitor IP, as received by the site (only for the limits; not stored in clear text).
     */
    record Registration(@NotBlank @Size(max = 254) String email, @JsonProperty("senha") @NotBlank @Size(max = 512) String password,
                    @JsonProperty("nome") @Size(max = 200) String name, @JsonProperty("nascimento") LocalDate birth, @JsonProperty("uf") @Size(max = 4) String stateCode, @JsonProperty("perfil") @Size(max = 32) String profile,
                    @JsonProperty("aceite") Boolean acceptance, @Size(max = 64) String ip) {}

    /** @param acceptance Acceptance of the current terms version; required when the account has not accepted it yet. */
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

    /** @param kind DEPUTADO, PROPOSICAO, TEMA or PLENARIO. @param target Chamber id; empty for the Plenary. */
    record Item(@JsonProperty("sessao") @NotBlank @Size(max = 100) String session, @JsonProperty("tipo") @Size(max = 16) String kind, @JsonProperty("alvo") @Size(max = 16) String target) {}

    /** @param frequency DIARIA, SEMANAL or NENHUMA. */
    record Frequency(@JsonProperty("sessao") @NotBlank @Size(max = 100) String session, @JsonProperty("frequencia") @Size(max = 16) String frequency) {}

    /** Unsubscribe link from the alerts e-mail, without a session. */
    record Unsubscribe(@JsonProperty("usuario") long user, @NotBlank @Size(max = 64) String token) {}

    /** @param source API address of the data sent to the model. @param load Date of the data load of that data. */
    record DataSlice(@JsonProperty("fonte") @NotBlank @Size(max = 300) String source, @JsonProperty("carga") @Size(max = 40) String load) {}

    /**
     * Report generated in the browser, to be saved. It carries neither the API key nor the data sent to the model,
     * only their origin.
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

    /** The session's user; 401 if the session does not exist or has expired. */
    @PostMapping("/sessao")
    AccountResponse.User session(@Valid @RequestBody Session s);

    /** Changes the profile of the session's account. */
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

    /** Followed items and the alert frequency. */
    @PostMapping("/seguimentos")
    AccountResponse.Following follows(@Valid @RequestBody Session s);

    @PostMapping("/seguir")
    ResponseEntity<Void> follow(@Valid @RequestBody Item i);

    @PostMapping("/deixar-de-seguir")
    ResponseEntity<Void> unfollow(@Valid @RequestBody Item i);

    @PostMapping("/frequencia")
    ResponseEntity<Void> frequency(@Valid @RequestBody Frequency f);

    /** Turns off the alerts of the link's account; 400 if the link does not match. */
    @PostMapping("/descadastro")
    ResponseEntity<Void> unsubscription(@Valid @RequestBody Unsubscribe d);

    /** Saved reports, without the text. */
    @PostMapping("/relatorios")
    List<AccountResponse.ReportSummary> reports(@Valid @RequestBody Session s);

    @PostMapping("/relatorios/salvar")
    AccountResponse.ReportSummary saveReport(@Valid @RequestBody NewReport r);

    @PostMapping("/relatorios/abrir")
    AccountResponse.SavedReport openReport(@Valid @RequestBody ReportId r);

    @PostMapping("/relatorios/excluir")
    ResponseEntity<Void> deleteReport(@Valid @RequestBody ReportId r);

    /** Active API keys, without the secret. */
    @PostMapping("/chaves")
    List<AccountResponse.ApiKey> keys(@Valid @RequestBody Session s);

    /** Creates a key; the response carries the full key, which cannot be seen again. */
    @PostMapping("/chaves/criar")
    AccountResponse.CreatedKey createKey(@Valid @RequestBody NewApiKey c);

    @PostMapping("/chaves/revogar")
    ResponseEntity<Void> revokeKey(@Valid @RequestBody KeyId c);

    @PostMapping("/uso")
    AccountResponse.AccountUsage usage(@Valid @RequestBody Session s);

    /** All of the account's personal data, as JSON (LGPD). */
    @PostMapping("/exportar")
    AccountResponse.Data export(@Valid @RequestBody Session s);
}
