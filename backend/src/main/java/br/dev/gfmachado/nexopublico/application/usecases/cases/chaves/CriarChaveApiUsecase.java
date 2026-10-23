package br.dev.gfmachado.nexopublico.application.usecases.cases.chaves;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.DadoInvalidoException;
import br.dev.gfmachado.nexopublico.core.port.conta.ChaveApiPorta;
import br.dev.gfmachado.nexopublico.core.rule.ChaveApiGerada;
import org.springframework.stereotype.Component;

/**
 * Cria uma chave de API pessoal (spec C3). A chave só é devolvida aqui: o banco guarda o hash. Até 3 ativas por
 * conta.
 */
@Component
public class CriarChaveApiUsecase implements Usecase<CriarChaveApiUsecase.Pedido, CriarChaveApiUsecase.Criada> {

    public static final int MAXIMO_ATIVAS = 3;

    public record Pedido(long usuarioId, String nome) {}

    /** @param chave A chave inteira, mostrada uma única vez. */
    public record Criada(long id, String chave, String prefixo) {}

    private final ChaveApiPorta chaves;

    public CriarChaveApiUsecase(ChaveApiPorta chaves) {
        this.chaves = chaves;
    }

    @Override
    public Criada executar(Pedido p) {
        String nome = p.nome() == null ? "" : p.nome().strip().replaceAll("\\s+", " ");
        if (nome.isEmpty()) nome = "Chave de API";
        if (nome.length() > 60) throw new DadoInvalidoException("nome", "Use um nome mais curto.");
        if (chaves.ativas(p.usuarioId()).size() >= MAXIMO_ATIVAS) {
            throw new DadoInvalidoException("nome", "Você já tem o número máximo de chaves. Revogue uma para criar outra.");
        }
        ChaveApiGerada.Nova nova = ChaveApiGerada.gerar();
        long id = chaves.criar(p.usuarioId(), nome, nova.prefixo(), nova.hash());
        return new Criada(id, nova.chave(), nova.prefixo());
    }
}
