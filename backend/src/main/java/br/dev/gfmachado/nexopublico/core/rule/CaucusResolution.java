package br.dev.gfmachado.nexopublico.core.rule;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Descobre qual bancada orientou o partido de um deputado numa votação.
 *
 * No Plenário, muitos partidos não orientam em nome próprio, e sim pela federação ou pelo bloco, com
 * siglas abreviadas pela Câmara: "Fdr PT-PCdoB-PV", "Bl MdbPsdRepPode", "Bl UniPpFdrPsdbCid...".
 * SortOrder de busca:
 *   1. o próprio partido: sigla igual ("PL", "Novo"), nome truncado pela Câmara em 10 letras
 *      ("Solidaried" para SOLIDARIEDADE) ou nome por extenso ("Podemos" para PODE);
 *   2. uma federação que lista o partido ("Fdr PSOL-REDE");
 *   3. um bloco cuja abreviação contém um pedaço que corresponde ao partido: "Bl MdbPsdRepPode" se divide em
 *      Mdb, Psd, Rep, Pode. Siglas curtas (até 4 letras: PSDB, PODE, MDB) exigem o pedaço exato, para "PSDB" não
 *      casar com "Psd"; siglas longas aceitam o início ("REPUBLICANOS" com "Rep", "AVANTE" com "Avan").
 *      Vence o pedaço mais longo; empate entre blocos diferentes é ambíguo e não resolve.
 *
 * Limitação: a Câmara trunca abreviações longas ("..."), e partidos no trecho cortado não são encontrados.
 * Lideranças (Governo, Maioria, Minoria, Oposição) nunca são a bancada de um partido.
 */
public final class CaucusResolution {

    private static final Pattern PEDACO = Pattern.compile("[A-Z][a-z]*");
    private static final int PEDACO_MINIMO = 2;
    private static final int SIGLA_CURTA = 4;
    private static final int TRUNCAMENTO_MINIMO = 6;
    private static final java.util.Set<String> LIDERANCAS = java.util.Set.of("GOVERNO", "MAIORIA", "MINORIA", "OPOSICAO");

    private CaucusResolution() {}

    public static Optional<String> bancadaDoPartido(String siglaPartido, Collection<String> bancadas) {
        if (siglaPartido == null || siglaPartido.isBlank()) return Optional.empty();
        String partido = normalizar(siglaPartido);

        for (String b : bancadas) {
            if (ehOProprioPartido(normalizar(b), partido)) return Optional.of(b);
        }
        for (String b : bancadas) {
            if (b.startsWith("Fdr ")) {
                for (String membro : b.substring(4).split("-")) {
                    if (normalizar(membro).equals(partido)) return Optional.of(b);
                }
            }
        }

        String melhor = null;
        int melhorTamanho = 0;
        boolean empate = false;
        for (String b : bancadas) {
            if (!b.startsWith("Bl ")) continue;
            for (String pedaco : pedacos(b.substring(3))) {
                String p = normalizar(pedaco);
                if (p.length() < PEDACO_MINIMO || p.equals("FDR") || !correspondeAoPedaco(partido, p)) continue;
                if (p.length() > melhorTamanho) {
                    melhor = b;
                    melhorTamanho = p.length();
                    empate = false;
                } else if (p.length() == melhorTamanho && !b.equals(melhor)) {
                    empate = true;
                }
            }
        }
        return melhor == null || empate ? Optional.empty() : Optional.of(melhor);
    }

    /** Sigla igual, nome truncado em 10 letras ("SOLIDARIED") ou nome por extenso da sigla ("PODEMOS"). */
    static boolean ehOProprioPartido(String bancada, String partido) {
        if (bancada.equals(partido)) return true;
        if (bancada.length() >= TRUNCAMENTO_MINIMO && partido.startsWith(bancada)) return true;
        return partido.length() >= SIGLA_CURTA && bancada.startsWith(partido) && !LIDERANCAS.contains(bancada);
    }

    /** Sigla curta: só o pedaço exato. Sigla longa: o pedaço pode ser o início dela (nomes abreviados). */
    static boolean correspondeAoPedaco(String partido, String pedaco) {
        return partido.length() <= SIGLA_CURTA ? partido.equals(pedaco) : partido.startsWith(pedaco);
    }

    static List<String> pedacos(String abreviacao) {
        List<String> partes = new ArrayList<>();
        Matcher m = PEDACO.matcher(abreviacao.replace("...", ""));
        while (m.find()) partes.add(m.group());
        return partes;
    }

    /** Sem acento, maiúsculas, só letras e dígitos: "União" → "UNIAO", "PCdoB" → "PCDOB". */
    static String normalizar(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]", "");
    }
}
