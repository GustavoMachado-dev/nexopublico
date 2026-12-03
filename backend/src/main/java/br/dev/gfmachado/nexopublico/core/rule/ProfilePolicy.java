package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.UsageProfile;
import br.dev.gfmachado.nexopublico.core.model.UserProfile;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.Period;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validation of the account profile. Full name: at least two words, from {@value #MIN_NAME} to
 * {@value #MAX_NAME} characters, only letters (accented included), spaces, apostrophe, hyphen and period. Age from
 * {@value #MIN_AGE} to {@value #MAX_AGE} years as of today (Brasília time). State: one of the 27 acronyms.
 */
public final class ProfilePolicy {

    public static final int MIN_NAME = 5;
    public static final int MAX_NAME = 120;
    public static final int MIN_AGE = 18;
    public static final int MAX_AGE = 120;
    public static final Set<String> STATES = Set.of("AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA", "MT", "MS", "MG",
            "PA", "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO");

    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{M}][\\p{L}\\p{M}'’.\\- ]*");

    private ProfilePolicy() {}

    /** Normalized profile (collapsed name spaces, uppercase state), or InvalidDataException on the first problem. */
    public static UserProfile validate(String name, LocalDate birth, String stateCode, String profile, LocalDate today) {
        /** Name: NFC, trimmed and with spaces collapsed; size, characters and at least two words. */
        String n = name == null ? "" : Normalizer.normalize(name, Normalizer.Form.NFC).strip().replaceAll("\\s+", " ");
        if (n.isEmpty()) throw new InvalidDataException("nome", "Informe o nome completo.");
        int size = n.codePointCount(0, n.length());
        if (size > MAX_NAME) throw new InvalidDataException("nome", "O nome pode ter no máximo " + MAX_NAME + " caracteres.");
        if (!NAME.matcher(n).matches()) throw new InvalidDataException("nome", "O nome contém caracteres inválidos.");
        if (size < MIN_NAME || n.split(" ").length < 2) throw new InvalidDataException("nome", "Informe nome e sobrenome.");

        /** Birth date: not in the future, age between {@value #MIN_AGE} and {@value #MAX_AGE} as of today. */
        if (birth == null) throw new InvalidDataException("nascimento", "Informe a data de nascimento.");
        if (birth.isAfter(today)) throw new InvalidDataException("nascimento", "Data de nascimento inválida.");
        int age = Period.between(birth, today).getYears();
        if (age < MIN_AGE) throw new InvalidDataException("nascimento", "É preciso ter pelo menos " + MIN_AGE + " anos para criar uma conta.");
        if (age > MAX_AGE) throw new InvalidDataException("nascimento", "Data de nascimento inválida.");

        /** State: one of the 27 acronyms. */
        String u = stateCode == null ? "" : stateCode.strip().toUpperCase(Locale.ROOT);
        if (!STATES.contains(u)) throw new InvalidDataException("uf", "Selecione a UF de residência.");

        /** Usage profile: one of the {@link UsageProfile} codes. */
        UsageProfile p;
        try {
            p = UsageProfile.fromCode(profile == null ? "" : profile.strip());
        } catch (IllegalArgumentException e) {
            throw new InvalidDataException("perfil", "Selecione o perfil de uso.");
        }

        return new UserProfile(n, birth, u, p);
    }
}
