package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.UpdateProfileUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmRegistrationUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.QueryPublicUsageUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmAccountDeletionUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmPasswordRecoveryUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ConfirmEmailChangeUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.EndSessionUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.SignInUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ExportAccountDataUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartRegistrationUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartAccountDeletionUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartPasswordRecoveryUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.StartEmailChangeUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.CleanUpAccountsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ListSessionsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.SignOutUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.AccountSessions;
import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.ValidateSessionUsecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCodeException;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCredentialsException;
import br.dev.gfmachado.nexopublico.core.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Contas de usuário (docs/spec-contas-ia-infra.md, C1). Cada operação numa transação; código ou senha errados não
 * desfazem a transação (noRollbackFor), para que a tentativa contada fique gravada.
 */
@Service
@Transactional(timeout = 10, noRollbackFor = {InvalidCodeException.class, InvalidCredentialsException.class})
public class AccountsService {

    private final StartRegistrationUsecase iniciarCadastro;
    private final ConfirmRegistrationUsecase confirmarCadastro;
    private final SignInUsecase entrar;
    private final ValidateSessionUsecase validarSessao;
    private final SignOutUsecase sair;
    private final ListSessionsUsecase listarSessoes;
    private final EndSessionUsecase encerrarSessao;
    private final StartPasswordRecoveryUsecase iniciarRecuperacao;
    private final ConfirmPasswordRecoveryUsecase confirmarRecuperacao;
    private final StartEmailChangeUsecase iniciarTrocaEmail;
    private final ConfirmEmailChangeUsecase confirmarTrocaEmail;
    private final StartAccountDeletionUsecase iniciarExclusao;
    private final ConfirmAccountDeletionUsecase confirmarExclusao;
    private final ExportAccountDataUsecase exportar;
    private final CleanUpAccountsUsecase limpar;
    private final UpdateProfileUsecase atualizarPerfil;
    private final QueryPublicUsageUsecase publico;

    public AccountsService(StartRegistrationUsecase iniciarCadastro, ConfirmRegistrationUsecase confirmarCadastro,
                         SignInUsecase entrar, ValidateSessionUsecase validarSessao, SignOutUsecase sair,
                         ListSessionsUsecase listarSessoes, EndSessionUsecase encerrarSessao,
                         StartPasswordRecoveryUsecase iniciarRecuperacao, ConfirmPasswordRecoveryUsecase confirmarRecuperacao,
                         StartEmailChangeUsecase iniciarTrocaEmail, ConfirmEmailChangeUsecase confirmarTrocaEmail,
                         StartAccountDeletionUsecase iniciarExclusao, ConfirmAccountDeletionUsecase confirmarExclusao,
                         ExportAccountDataUsecase exportar, CleanUpAccountsUsecase limpar, UpdateProfileUsecase atualizarPerfil,
                         QueryPublicUsageUsecase publico) {
        this.iniciarCadastro = iniciarCadastro;
        this.confirmarCadastro = confirmarCadastro;
        this.entrar = entrar;
        this.validarSessao = validarSessao;
        this.sair = sair;
        this.listarSessoes = listarSessoes;
        this.encerrarSessao = encerrarSessao;
        this.iniciarRecuperacao = iniciarRecuperacao;
        this.confirmarRecuperacao = confirmarRecuperacao;
        this.iniciarTrocaEmail = iniciarTrocaEmail;
        this.confirmarTrocaEmail = confirmarTrocaEmail;
        this.iniciarExclusao = iniciarExclusao;
        this.confirmarExclusao = confirmarExclusao;
        this.exportar = exportar;
        this.limpar = limpar;
        this.atualizarPerfil = atualizarPerfil;
        this.publico = publico;
    }

    public void iniciarCadastro(StartRegistrationUsecase.Input p) { iniciarCadastro.executar(p); }

    public AccountSessions.OpenSession confirmarCadastro(ConfirmRegistrationUsecase.Input p) { return confirmarCadastro.executar(p); }

    public AccountSessions.OpenSession entrar(SignInUsecase.Input p) { return entrar.executar(p); }

    public Optional<User> usuarioDaSessao(String token) { return validarSessao.executar(token); }

    /** Usuário da sessão, ou 401: para as operações de quem está logado. */
    public User exigirSessao(String token) {
        return validarSessao.executar(token).orElseThrow(() -> new InvalidCredentialsException("Sessão inválida ou expirada."));
    }

    public void atualizarPerfil(UpdateProfileUsecase.Input p) { atualizarPerfil.executar(p); }

    public void sair(SignOutUsecase.Input p) { sair.executar(p); }

    public List<ListSessionsUsecase.Session> sessoes(ListSessionsUsecase.Input p) { return listarSessoes.executar(p); }

    public void encerrarSessao(EndSessionUsecase.Input p) { encerrarSessao.executar(p); }

    public void iniciarRecuperacao(StartPasswordRecoveryUsecase.Input p) { iniciarRecuperacao.executar(p); }

    public void confirmarRecuperacao(ConfirmPasswordRecoveryUsecase.Input p) { confirmarRecuperacao.executar(p); }

    public void iniciarTrocaEmail(StartEmailChangeUsecase.Input p) { iniciarTrocaEmail.executar(p); }

    public void confirmarTrocaEmail(ConfirmEmailChangeUsecase.Input p) { confirmarTrocaEmail.executar(p); }

    public void iniciarExclusao(StartAccountDeletionUsecase.Input p) { iniciarExclusao.executar(p); }

    public void confirmarExclusao(ConfirmAccountDeletionUsecase.Input p) { confirmarExclusao.executar(p); }

    @Transactional(readOnly = true, timeout = 10)
    public ExportAccountDataUsecase.Data exportar(long usuarioId) { return exportar.executar(usuarioId); }

    @Transactional(readOnly = true, timeout = 5)
    public QueryPublicUsageUsecase.PublicStats publico(java.time.LocalDate hoje) { return publico.executar(hoje); }

    @Transactional(timeout = 120)
    public CleanUpAccountsUsecase.Summary limpar() { return limpar.executar(null); }
}
