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
 * Validação do perfil da conta. Nome completo: ao menos duas palavras, de {@value #NOME_MINIMO} a
 * {@value #NOME_MAXIMO} caracteres, só letras (com acentos), espaços, apóstrofo, hífen e ponto. Idade de
 * {@value #IDADE_MINIMA} a {@value #IDADE_MAXIMA} anos na data de hoje (Brasília). UF: uma das 27 siglas.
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

    /** Profile normalizado (espaços do nome reduzidos, UF em maiúsculas), ou InvalidDataException no primeiro problema. */
    public static UserProfile validate(String nome, LocalDate nascimento, String uf, String perfil, LocalDate hoje) {
        String n = nome == null ? "" : Normalizer.normalize(nome, Normalizer.Form.NFC).strip().replaceAll("\\s+", " ");
        if (n.isEmpty()) throw new InvalidDataException("nome", "Informe o nome completo.");
        int size = n.codePointCount(0, n.length());
        if (size > MAX_NAME) throw new InvalidDataException("nome", "O nome pode ter no máximo " + MAX_NAME + " caracteres.");
        if (!NAME.matcher(n).matches()) throw new InvalidDataException("nome", "O nome contém caracteres inválidos.");
        if (size < MIN_NAME || n.split(" ").length < 2) throw new InvalidDataException("nome", "Informe nome e sobrenome.");

        if (nascimento == null) throw new InvalidDataException("nascimento", "Informe a data de nascimento.");
        if (nascimento.isAfter(hoje)) throw new InvalidDataException("nascimento", "Data de nascimento inválida.");
        int age = Period.between(nascimento, hoje).getYears();
        if (age < MIN_AGE) throw new InvalidDataException("nascimento", "É preciso ter pelo menos " + MIN_AGE + " anos para criar uma conta.");
        if (age > MAX_AGE) throw new InvalidDataException("nascimento", "Data de nascimento inválida.");

        String u = uf == null ? "" : uf.strip().toUpperCase(Locale.ROOT);
        if (!STATES.contains(u)) throw new InvalidDataException("uf", "Selecione a UF de residência.");

        UsageProfile p;
        try {
            p = UsageProfile.valueOf(perfil == null ? "" : perfil.strip());
        } catch (IllegalArgumentException e) {
            throw new InvalidDataException("perfil", "Selecione o perfil de uso.");
        }
        return new UserProfile(n, nascimento, u, p);
    }
}
