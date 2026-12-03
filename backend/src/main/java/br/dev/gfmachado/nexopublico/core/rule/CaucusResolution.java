package br.dev.gfmachado.nexopublico.core.rule;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Finds which caucus gave the voting guidance for a deputy's party in a voting event.
 *
 * In the Plenary, many parties do not give guidance in their own name but through their federation or bloc,
 * with acronyms abbreviated by the Chamber: "Fdr PT-PCdoB-PV", "Bl MdbPsdRepPode", "Bl UniPpFdrPsdbCid...".
 * Search order:
 *   1. the party itself: same acronym ("PL", "Novo"), name truncated by the Chamber to 10 letters
 *      ("Solidaried" for SOLIDARIEDADE) or full name ("Podemos" for PODE);
 *   2. a federation that lists the party ("Fdr PSOL-REDE");
 *   3. a bloc whose abbreviation contains a chunk matching the party: "Bl MdbPsdRepPode" splits into
 *      Mdb, Psd, Rep, Pode. Short acronyms (up to 4 letters: PSDB, PODE, MDB) require the exact chunk, so "PSDB"
 *      does not match "Psd"; long acronyms accept a prefix ("REPUBLICANOS" with "Rep", "AVANTE" with "Avan").
 *      The longest chunk wins; a tie between different blocs is ambiguous and does not resolve.
 *
 * Limitation: the Chamber truncates long abbreviations ("..."), and parties in the cut-off part are not found.
 * Leaderships (Governo, Maioria, Minoria, Oposição) are never a party's caucus.
 */
public final class CaucusResolution {

    private static final Pattern CHUNK = Pattern.compile("[A-Z][a-z]*");
    private static final int MIN_CHUNK = 2;
    private static final int SHORT_ACRONYM = 4;
    private static final int MIN_TRUNCATION = 6;
    private static final Set<String> LEADERSHIPS = Set.of("GOVERNO", "MAIORIA", "MINORIA", "OPOSICAO");

    private CaucusResolution() {}

    /** Caucus that gave the party's guidance, among the voting event's caucuses; empty if none or ambiguous. */
    public static Optional<String> partyCaucus(String partyAcronym, Collection<String> caucuses) {
        if (partyAcronym == null || partyAcronym.isBlank()) return Optional.empty();

        String party = normalize(partyAcronym);

        /** 1. The party itself: same acronym, name truncated to 10 letters or full name. */
        Optional<String> own = caucuses.stream()
            .filter(b -> isOwnParty(normalize(b), party))
        .findFirst();

        if (own.isPresent()) return own;

        /** 2. A federation that lists the party ("Fdr PSOL-REDE"). */
        Optional<String> federation = caucuses.stream()
            .filter(b -> b.startsWith("Fdr "))
            .filter(
                b -> Arrays.stream(b.substring(4).split("-"))
                .anyMatch(member -> normalize(member).equals(party))
            )
        .findFirst();

        if (federation.isPresent()) return federation;

        /** 3. A bloc chunk matching the party: the longest chunk wins; a tie between different blocs does not resolve. */
        String best = null;
        int bestSize = 0;
        boolean tie = false;

        for (String b : caucuses) {
            if (!b.startsWith("Bl ")) continue;
            for (String chunk : chunks(b.substring(3))) {
                String p = normalize(chunk);
                if (p.length() < MIN_CHUNK || p.equals("FDR") || !matchesChunk(party, p)) continue;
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

    /** Same acronym, name truncated to 10 letters ("SOLIDARIED") or the acronym's full name ("PODEMOS"). */
    static boolean isOwnParty(String caucus, String party) {
        if (caucus.equals(party)) return true;
        if (caucus.length() >= MIN_TRUNCATION && party.startsWith(caucus)) return true;
        return party.length() >= SHORT_ACRONYM && caucus.startsWith(party) && !LEADERSHIPS.contains(caucus);
    }

    /** Short acronym: only the exact chunk. Long acronym: the chunk may be its prefix (abbreviated names). */
    static boolean matchesChunk(String party, String chunk) {
        return party.length() <= SHORT_ACRONYM ? party.equals(chunk) : party.startsWith(chunk);
    }

    /** Chunks of a bloc abbreviation, each starting with an uppercase letter: "MdbPsdRepPode" → Mdb, Psd, Rep, Pode. */
    static List<String> chunks(String abbreviation) {
        return CHUNK.matcher(abbreviation.replace("...", ""))
            .results()
            .map(MatchResult::group)
        .toList();
    }

    /** No accents, uppercase, letters and digits only: "União" → "UNIAO", "PCdoB" → "PCDOB". */
    static String normalize(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "")
            .toUpperCase(Locale.ROOT)
        .replaceAll("[^A-Z0-9]", "");
    }
}
