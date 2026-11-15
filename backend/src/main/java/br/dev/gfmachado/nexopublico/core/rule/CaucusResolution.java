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

    private static final Pattern CHUNK = Pattern.compile("[A-Z][a-z]*");
    private static final int MIN_CHUNK = 2;
    private static final int SHORT_ACRONYM = 4;
    private static final int MIN_TRUNCATION = 6;
    private static final java.util.Set<String> LIDERANCAS = java.util.Set.of("GOVERNO", "MAIORIA", "MINORIA", "OPOSICAO");

    private CaucusResolution() {}

    public static Optional<String> partyCaucus(String siglaPartido, Collection<String> caucuses) {
        if (siglaPartido == null || siglaPartido.isBlank()) return Optional.empty();
        String partido = normalize(siglaPartido);

        for (String b : caucuses) {
            if (isOwnParty(normalize(b), partido)) return Optional.of(b);
        }
        for (String b : caucuses) {
            if (b.startsWith("Fdr ")) {
                for (String membro : b.substring(4).split("-")) {
                    if (normalize(membro).equals(partido)) return Optional.of(b);
                }
            }
        }

        String best = null;
        int bestSize = 0;
        boolean tie = false;
        for (String b : caucuses) {
            if (!b.startsWith("Bl ")) continue;
            for (String chunk : chunks(b.substring(3))) {
                String p = normalize(chunk);
                if (p.length() < MIN_CHUNK || p.equals("FDR") || !matchesChunk(partido, p)) continue;
                if (p.length() > bestSize) {
                    best = b;
                    bestSize = p.length();
                    tie = false;
                } else if (p.length() == bestSize && !b.equals(best)) {
                    tie = true;
                }
            }
        }
        return best == null || tie ? Optional.empty() : Optional.of(best);
    }

    /** Sigla igual, nome truncado em 10 letras ("SOLIDARIED") ou nome por extenso da sigla ("PODEMOS"). */
    static boolean isOwnParty(String bancada, String partido) {
        if (bancada.equals(partido)) return true;
        if (bancada.length() >= MIN_TRUNCATION && partido.startsWith(bancada)) return true;
        return partido.length() >= SHORT_ACRONYM && bancada.startsWith(partido) && !LIDERANCAS.contains(bancada);
    }

    /** Sigla curta: só o pedaço exato. Sigla longa: o pedaço pode ser o início dela (nomes abreviados). */
    static boolean matchesChunk(String partido, String chunk) {
        return partido.length() <= SHORT_ACRONYM ? partido.equals(chunk) : partido.startsWith(chunk);
    }

    static List<String> chunks(String abbreviation) {
        List<String> parts = new ArrayList<>();
        Matcher m = CHUNK.matcher(abbreviation.replace("...", ""));
        while (m.find()) parts.add(m.group());
        return parts;
    }

    /** Sem acento, maiúsculas, só letras e dígitos: "União" → "UNIAO", "PCdoB" → "PCDOB". */
    static String normalize(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]", "");
    }
}
