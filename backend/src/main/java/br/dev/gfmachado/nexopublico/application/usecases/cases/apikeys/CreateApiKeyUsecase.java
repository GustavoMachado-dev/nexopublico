package br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyPort;
import br.dev.gfmachado.nexopublico.core.rule.GeneratedApiKey;
import org.springframework.stereotype.Component;

/**
 * Creates a personal API key (spec C3). The key is only returned here: the database stores the hash. Up to 3 active
 * per account.
 */
@Component
public class CreateApiKeyUsecase implements Usecase<CreateApiKeyUsecase.Input, CreateApiKeyUsecase.Created> {

    public static final int MAX_ACTIVE = 3;

    public record Input(long userId, String name) {}

    /** @param key The full key, shown only once. */
    public record Created(long id, String key, String prefix) {}

    private final ApiKeyPort keys;

    public CreateApiKeyUsecase(ApiKeyPort keys) {
        this.keys = keys;
    }

    @Override
    public Created execute(Input p) {
        String name = p.name() == null ? "" : p.name().strip().replaceAll("\\s+", " ");
        if (name.isEmpty()) name = "Chave de API";
        if (name.length() > 60) throw new InvalidDataException("nome", "Use um nome mais curto.");
        if (keys.allActive(p.userId()).size() >= MAX_ACTIVE) {
            throw new InvalidDataException("nome", "Você já tem o número máximo de chaves. Revogue uma para criar outra.");
        }
        GeneratedApiKey.NewEntry created = GeneratedApiKey.generate();
        long id = keys.create(p.userId(), name, created.prefix(), created.hash());
        return new Created(id, created.key(), created.prefix());
    }
}
