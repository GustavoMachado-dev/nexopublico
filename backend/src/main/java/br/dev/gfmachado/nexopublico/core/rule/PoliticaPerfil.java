package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.exception.DadoInvalidoException;
import br.dev.gfmachado.nexopublico.core.model.PerfilUso;
import br.dev.gfmachado.nexopublico.core.model.PerfilUsuario;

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
public final class PoliticaPerfil {

    public static final int NOME_MINIMO = 5;
    public static final int NOME_MAXIMO = 120;
    public static final int IDADE_MINIMA = 13;
    public static final int IDADE_MAXIMA = 120;
    public static final Set<String> UFS = Set.of("AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA", "MT", "MS", "MG",
            "PA", "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO");

    private static final Pattern NOME = Pattern.compile("[\\p{L}\\p{M}][\\p{L}\\p{M}'’.\\- ]*");

    private PoliticaPerfil() {}

    /** Perfil normalizado (espaços do nome reduzidos, UF em maiúsculas), ou DadoInvalidoException no primeiro problema. */
    public static PerfilUsuario validar(String nome, LocalDate nascimento, String uf, String perfil, LocalDate hoje) {
        String n = nome == null ? "" : Normalizer.normalize(nome, Normalizer.Form.NFC).strip().replaceAll("\\s+", " ");
        if (n.isEmpty()) throw new DadoInvalidoException("nome", "Informe o nome completo.");
        int tamanho = n.codePointCount(0, n.length());
        if (tamanho > NOME_MAXIMO) throw new DadoInvalidoException("nome", "O nome pode ter no máximo " + NOME_MAXIMO + " caracteres.");
        if (!NOME.matcher(n).matches()) throw new DadoInvalidoException("nome", "Use só letras, espaços, apóstrofo e hífen no nome.");
        if (tamanho < NOME_MINIMO || n.split(" ").length < 2) throw new DadoInvalidoException("nome", "Informe o nome completo (nome e sobrenome).");

        if (nascimento == null) throw new DadoInvalidoException("nascimento", "Informe a data de nascimento.");
        if (nascimento.isAfter(hoje)) throw new DadoInvalidoException("nascimento", "A data de nascimento está no futuro.");
        int idade = Period.between(nascimento, hoje).getYears();
        if (idade < IDADE_MINIMA) throw new DadoInvalidoException("nascimento", "É preciso ter pelo menos " + IDADE_MINIMA + " anos para criar uma conta.");
        if (idade > IDADE_MAXIMA) throw new DadoInvalidoException("nascimento", "Confira a data de nascimento.");

        String u = uf == null ? "" : uf.strip().toUpperCase(Locale.ROOT);
        if (!UFS.contains(u)) throw new DadoInvalidoException("uf", "Escolha a UF onde você mora.");

        PerfilUso p;
        try {
            p = PerfilUso.valueOf(perfil == null ? "" : perfil.strip());
        } catch (IllegalArgumentException e) {
            throw new DadoInvalidoException("perfil", "Escolha o perfil que melhor descreve você.");
        }
        return new PerfilUsuario(n, nascimento, u, p);
    }
}
