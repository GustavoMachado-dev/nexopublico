package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.AtualizarPerfilUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ConfirmarCadastroUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ConsultarPublicoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ConfirmarExclusaoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ConfirmarRecuperacaoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ConfirmarTrocaEmailUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.EncerrarSessaoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.EntrarUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ExportarDadosContaUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.IniciarCadastroUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.IniciarExclusaoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.IniciarRecuperacaoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.IniciarTrocaEmailUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.LimparContasUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ListarSessoesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.SairUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.SessoesConta;
import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ValidarSessaoUsecase;
import br.dev.gfmachado.nexopublico.core.exception.CodigoInvalidoException;
import br.dev.gfmachado.nexopublico.core.exception.CredenciaisInvalidasException;
import br.dev.gfmachado.nexopublico.core.model.Usuario;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Contas de usuário (docs/spec-contas-ia-infra.md, C1). Cada operação numa transação; código ou senha errados não
 * desfazem a transação (noRollbackFor), para que a tentativa contada fique gravada.
 */
@Service
@Transactional(timeout = 10, noRollbackFor = {CodigoInvalidoException.class, CredenciaisInvalidasException.class})
public class ContasService {

    private final IniciarCadastroUsecase iniciarCadastro;
    private final ConfirmarCadastroUsecase confirmarCadastro;
    private final EntrarUsecase entrar;
    private final ValidarSessaoUsecase validarSessao;
    private final SairUsecase sair;
    private final ListarSessoesUsecase listarSessoes;
    private final EncerrarSessaoUsecase encerrarSessao;
    private final IniciarRecuperacaoUsecase iniciarRecuperacao;
    private final ConfirmarRecuperacaoUsecase confirmarRecuperacao;
    private final IniciarTrocaEmailUsecase iniciarTrocaEmail;
    private final ConfirmarTrocaEmailUsecase confirmarTrocaEmail;
    private final IniciarExclusaoUsecase iniciarExclusao;
    private final ConfirmarExclusaoUsecase confirmarExclusao;
    private final ExportarDadosContaUsecase exportar;
    private final LimparContasUsecase limpar;
    private final AtualizarPerfilUsecase atualizarPerfil;
    private final ConsultarPublicoUsecase publico;

    public ContasService(IniciarCadastroUsecase iniciarCadastro, ConfirmarCadastroUsecase confirmarCadastro,
                         EntrarUsecase entrar, ValidarSessaoUsecase validarSessao, SairUsecase sair,
                         ListarSessoesUsecase listarSessoes, EncerrarSessaoUsecase encerrarSessao,
                         IniciarRecuperacaoUsecase iniciarRecuperacao, ConfirmarRecuperacaoUsecase confirmarRecuperacao,
                         IniciarTrocaEmailUsecase iniciarTrocaEmail, ConfirmarTrocaEmailUsecase confirmarTrocaEmail,
                         IniciarExclusaoUsecase iniciarExclusao, ConfirmarExclusaoUsecase confirmarExclusao,
                         ExportarDadosContaUsecase exportar, LimparContasUsecase limpar, AtualizarPerfilUsecase atualizarPerfil,
                         ConsultarPublicoUsecase publico) {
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

    public void iniciarCadastro(IniciarCadastroUsecase.Pedido p) { iniciarCadastro.executar(p); }

    public SessoesConta.SessaoAberta confirmarCadastro(ConfirmarCadastroUsecase.Pedido p) { return confirmarCadastro.executar(p); }

    public SessoesConta.SessaoAberta entrar(EntrarUsecase.Pedido p) { return entrar.executar(p); }

    public Optional<Usuario> usuarioDaSessao(String token) { return validarSessao.executar(token); }

    /** Usuário da sessão, ou 401: para as operações de quem está logado. */
    public Usuario exigirSessao(String token) {
        return validarSessao.executar(token).orElseThrow(() -> new CredenciaisInvalidasException("Sessão inválida ou expirada."));
    }

    public void atualizarPerfil(AtualizarPerfilUsecase.Pedido p) { atualizarPerfil.executar(p); }

    public void sair(SairUsecase.Pedido p) { sair.executar(p); }

    public List<ListarSessoesUsecase.Sessao> sessoes(ListarSessoesUsecase.Pedido p) { return listarSessoes.executar(p); }

    public void encerrarSessao(EncerrarSessaoUsecase.Pedido p) { encerrarSessao.executar(p); }

    public void iniciarRecuperacao(IniciarRecuperacaoUsecase.Pedido p) { iniciarRecuperacao.executar(p); }

    public void confirmarRecuperacao(ConfirmarRecuperacaoUsecase.Pedido p) { confirmarRecuperacao.executar(p); }

    public void iniciarTrocaEmail(IniciarTrocaEmailUsecase.Pedido p) { iniciarTrocaEmail.executar(p); }

    public void confirmarTrocaEmail(ConfirmarTrocaEmailUsecase.Pedido p) { confirmarTrocaEmail.executar(p); }

    public void iniciarExclusao(IniciarExclusaoUsecase.Pedido p) { iniciarExclusao.executar(p); }

    public void confirmarExclusao(ConfirmarExclusaoUsecase.Pedido p) { confirmarExclusao.executar(p); }

    @Transactional(readOnly = true, timeout = 10)
    public ExportarDadosContaUsecase.Dados exportar(long usuarioId) { return exportar.executar(usuarioId); }

    @Transactional(readOnly = true, timeout = 5)
    public ConsultarPublicoUsecase.Publico publico(java.time.LocalDate hoje) { return publico.executar(hoje); }

    @Transactional(timeout = 120)
    public LimparContasUsecase.Resumo limpar() { return limpar.executar(null); }
}
