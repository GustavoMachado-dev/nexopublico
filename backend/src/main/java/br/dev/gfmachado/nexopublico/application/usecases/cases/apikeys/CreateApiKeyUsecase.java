package br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyPort;
import br.dev.gfmachado.nexopublico.core.rule.GeneratedApiKey;
import org.springframework.stereotype.Component;

import java.util.OptionalLong;

/**
 * Creates a personal API key (spec C3). The key is returned only here; the database stores
 * its hash. An account has at most {@value #MAX_ACTIVE} active keys.
 */
@Component
public class CreateApiKeyUsecase implements Usecase<CreateApiKeyUsecase.Input, CreateApiKeyUsecase.Created> {

    /** Maximum number of active keys per account. */
    public static final int MAX_ACTIVE = 3;

    /** Longest key name accepted, after the spaces are collapsed. */
    private static final int MAX_NAME_LENGTH = 60;

    /** Name of a key created without one. */
    private static final String DEFAULT_NAME = "Chave de API Padrao";

    /** Identifies the signed-in user and carries the typed key name, possibly null or blank. */
    public record Input(
        long userId,
        String name
    ) {}

    /**
     * Holds the new key's id, the full key and its displayed prefix.
     *
     * @param key the full key, shown only once
     */
    public record Created(
        long id,
        String key,
        String prefix
    ) {}

    private final ApiKeyPort keys;

    /** Uses the key port to count and store keys. */
    public CreateApiKeyUsecase(ApiKeyPort keys) {
        this.keys = keys;
    }

    /**
     * Normalizes the name before generating the key. The port checks the active key cap and
     * stores the key under a lock on the account.
     *
     * @throws InvalidDataException (400) when the name is longer than {@value #MAX_NAME_LENGTH}
     *     characters or the account already has {@value #MAX_ACTIVE} active keys
     */
    @Override
    public Created execute(Input p) {
        String name = normalizedName(p.name());

        if (name.length() > MAX_NAME_LENGTH) {
            throw new InvalidDataException(
                "nome",
                "Use um nome mais curto."
            );
        }

        GeneratedApiKey.NewEntry created = GeneratedApiKey.generate();

        OptionalLong id = keys.create(
            p.userId(),
            name,
            created.prefix(),
            created.hash(),
            MAX_ACTIVE
        );

        if (id.isEmpty()) {
            throw new InvalidDataException(
                "nome",
                "Você já tem o número máximo de chaves. Revogue uma para criar outra."
            );
        }

        return new Created(
            id.getAsLong(),
            created.key(),
            created.prefix()
        );
    }

    /** Strips the name and collapses inner whitespace; a missing or blank name becomes {@link #DEFAULT_NAME}. */
    private static String normalizedName(String name) {
        String n = name == null ? "" : name.strip().replaceAll("\\s+", " ");
        return n.isEmpty() ? DEFAULT_NAME : n;
    }
}
