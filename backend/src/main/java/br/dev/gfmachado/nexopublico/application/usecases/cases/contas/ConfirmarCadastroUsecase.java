package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.CodigoInvalidoException;
import br.dev.gfmachado.nexopublico.core.model.FinalidadeCodigo;
import br.dev.gfmachado.nexopublico.core.model.ParametrosConta;
import br.dev.gfmachado.nexopublico.core.model.Usuario;
import br.dev.gfmachado.nexopublico.core.port.conta.CadastroPendentePorta;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import br.dev.gfmachado.nexopublico.core.rule.CodigoVerificacao;
import br.dev.gfmachado.nexopublico.core.rule.EmailNormalizado;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Segundo passo do cadastro: confere o código do cadastro pendente, cria a conta e abre a sessão. Código errado,
 * expirado ou com {@value CodigosConta#TENTATIVAS} tentativas: 400, sempre com a mesma mensagem.
 */
@Component
public class ConfirmarCadastroUsecase implements Usecase<ConfirmarCadastroUsecase.Pedido, SessoesConta.SessaoAberta> {

    public record Pedido(String email, String codigo, String userAgent) {}

    private final CadastroPendentePorta pendentes;
    private final UsuarioPorta usuarios;
    private final SessoesConta sessoes;
    private final ParametrosConta parametros;

    public ConfirmarCadastroUsecase(CadastroPendentePorta pendentes, UsuarioPorta usuarios, SessoesConta sessoes,
                                    ParametrosConta parametros) {
        this.pendentes = pendentes;
        this.usuarios = usuarios;
        this.sessoes = sessoes;
        this.parametros = parametros;
    }

    @Override
    public SessoesConta.SessaoAberta executar(Pedido p) {
        String chave = EmailNormalizado.de(p.email()).map(EmailNormalizado::chave).orElseThrow(CodigoInvalidoException::new);
        CadastroPendentePorta.Pendente pendente = pendentes.buscar(chave)
                .filter(x -> x.expiraEm().isAfter(OffsetDateTime.now(ZoneOffset.UTC)))
                .orElseThrow(CodigoInvalidoException::new);
        if (pendente.tentativas() >= CodigosConta.TENTATIVAS) throw new CodigoInvalidoException();
        if (!CodigoVerificacao.confere(pendente.codigoHash(), parametros.segredoCodigos(), FinalidadeCodigo.CADASTRO, chave, p.codigo())) {
            pendentes.contarTentativa(chave);
            throw new CodigoInvalidoException();
        }
        pendentes.apagar(chave);
        long id = usuarios.criar(pendente.email(), pendente.senhaHash(), pendente.perfil(), pendente.aceiteVersao(),
                pendente.aceiteEm()).orElseThrow(CodigoInvalidoException::new);
        Usuario usuario = usuarios.porId(id).orElseThrow().usuario();
        return sessoes.abrir(usuario, p.userAgent());
    }
}
