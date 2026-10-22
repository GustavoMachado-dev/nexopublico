package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.DadoInvalidoException;
import br.dev.gfmachado.nexopublico.core.model.FinalidadeCodigo;
import br.dev.gfmachado.nexopublico.core.model.ParametrosConta;
import br.dev.gfmachado.nexopublico.core.model.PerfilUsuario;
import br.dev.gfmachado.nexopublico.core.port.conta.CadastroPendentePorta;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import br.dev.gfmachado.nexopublico.core.rule.CodigoVerificacao;
import br.dev.gfmachado.nexopublico.core.rule.EmailNormalizado;
import br.dev.gfmachado.nexopublico.core.rule.PoliticaPerfil;
import br.dev.gfmachado.nexopublico.core.rule.PoliticaPrivacidade;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Primeiro passo do cadastro: valida o e-mail, a senha e o perfil (PoliticaPerfil), guarda o cadastro pendente e envia o código. Se o e-mail
 * já tem conta, envia um aviso a ele em vez do código; a resposta é a mesma nos dois casos, para não revelar quem
 * tem conta. A conta só existe depois de ConfirmarCadastroUsecase.
 */
@Component
public class IniciarCadastroUsecase implements Usecase<IniciarCadastroUsecase.Pedido, Void> {

    /**
     * @param chaveIp IPv4 ou /64 de quem pediu (EnderecoIp); null se desconhecido.
     * @param hoje    Data de hoje em Brasília, para a idade.
     */
    public record Pedido(String email, String senha, String nome, LocalDate nascimento, String uf, String perfil, boolean aceite,
                         String chaveIp, LocalDate hoje) {}

    private final UsuarioPorta usuarios;
    private final CadastroPendentePorta pendentes;
    private final SenhaNova senhaNova;
    private final LimitesConta limites;
    private final CorreioConta correio;
    private final ParametrosConta parametros;

    public IniciarCadastroUsecase(UsuarioPorta usuarios, CadastroPendentePorta pendentes, SenhaNova senhaNova,
                                  LimitesConta limites, CorreioConta correio, ParametrosConta parametros) {
        this.usuarios = usuarios;
        this.pendentes = pendentes;
        this.senhaNova = senhaNova;
        this.limites = limites;
        this.correio = correio;
        this.parametros = parametros;
    }

    @Override
    public Void executar(Pedido p) {
        String email = EmailNormalizado.de(p.email())
                .orElseThrow(() -> new DadoInvalidoException("email", "Informe um e-mail válido."));
        String chave = EmailNormalizado.chave(email);
        PerfilUsuario perfil = PoliticaPerfil.validar(p.nome(), p.nascimento(), p.uf(), p.perfil(), p.hoje());
        if (!p.aceite()) throw new DadoInvalidoException("aceite", "Aceite os Termos de uso e a Política de privacidade para continuar.");
        String senhaHash = senhaNova.validarEGerarHash(p.senha());
        limites.envioDeCodigo(chave, p.chaveIp());

        if (usuarios.porEmail(chave).isPresent()) {
            var m = MensagensConta.cadastroJaExiste(parametros.siteUrl());
            correio.aviso("AVISO_CADASTRO_EXISTENTE", null, email, m.assunto(), m.texto());
            return null;
        }
        limites.cadastro(p.chaveIp());
        String codigo = CodigoVerificacao.gerar();
        pendentes.salvar(chave, email, senhaHash, perfil, PoliticaPrivacidade.VERSAO,
                CodigoVerificacao.hash(parametros.segredoCodigos(), FinalidadeCodigo.CADASTRO, chave, codigo),
                OffsetDateTime.now(ZoneOffset.UTC).plus(CodigosConta.VALIDADE));
        var m = MensagensConta.codigoCadastro(codigo);
        correio.codigo("CODIGO_CADASTRO", null, email, m.assunto(), m.texto());
        return null;
    }
}
