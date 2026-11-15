package br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyPort;
import br.dev.gfmachado.nexopublico.core.rule.GeneratedApiKey;
import org.springframework.stereotype.Component;

/**
 * Cria uma chave de API pessoal (spec C3). A chave só é devolvida aqui: o banco guarda o hash. Até 3 ativas por
 * conta.
 */
@Component
public class CreateApiKeyUsecase implements Usecase<CreateApiKeyUsecase.Input, CreateApiKeyUsecase.Created> {

    public static final int MAX_ACTIVE = 3;

    public record Input(long userId, String nome) {}

    /** @param chave A chave inteira, mostrada uma única vez. */
    public record Created(long id, String chave, String prefixo) {}

    private final ApiKeyPort chaves;

    public CreateApiKeyUsecase(ApiKeyPort chaves) {
        this.chaves = chaves;
    }

    @Override
    public Created execute(Input p) {
        String nome = p.nome() == null ? "" : p.nome().strip().replaceAll("\\s+", " ");
        if (nome.isEmpty()) nome = "Chave de API";
        if (nome.length() > 60) throw new InvalidDataException("nome", "Use um nome mais curto.");
        if (chaves.allActive(p.userId()).size() >= MAX_ACTIVE) {
            throw new InvalidDataException("nome", "Você já tem o número máximo de chaves. Revogue uma para criar outra.");
        }
        GeneratedApiKey.NewEntry created = GeneratedApiKey.generate();
        long id = chaves.create(p.userId(), nome, created.prefixo(), created.hash());
        return new Created(id, created.chave(), created.prefixo());
    }
}
