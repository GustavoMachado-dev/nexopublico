package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Real caucuses from a Plenary voting event in 2024. */
class CaucusResolutionTest {

    private static final List<String> CAUCUSES = List.of(
            "Bl UniPpFdrPsdbCid...", "Governo", "Minoria", "Maioria", "Bl MdbPsdRepPode", "PL", "Novo",
            "Fdr PT-PCdoB-PV", "PSB", "Oposição", "Fdr PSOL-REDE");

    @ParameterizedTest
    @CsvSource({
            "PL,           PL",
            "NOVO,         Novo",
            "PT,           Fdr PT-PCdoB-PV",
            "PCdoB,        Fdr PT-PCdoB-PV",
            "PSOL,         Fdr PSOL-REDE",
            "MDB,          Bl MdbPsdRepPode",
            "PSD,          Bl MdbPsdRepPode",
            "REPUBLICANOS, Bl MdbPsdRepPode",
            "PODE,         Bl MdbPsdRepPode",
            "UNIÃO,        Bl UniPpFdrPsdbCid...",
            "PP,           Bl UniPpFdrPsdbCid...",
            "PSDB,         Bl UniPpFdrPsdbCid...",
            "Cidadania,    Bl UniPpFdrPsdbCid..."
    })
    void findsCaucus(String party, String caucus) {
        assertThat(CaucusResolution.partyCaucus(party, CAUCUSES)).contains(caucus);
    }

    /** Real caucuses from 2025: new blocs and names that are truncated or spelled out in full. */
    private static final List<String> CAUCUSES_2025 = List.of(
            "Novo", "Oposição", "Minoria", "Fdr PSOL-REDE", "Governo", "Maioria", "Fdr PT-PCdoB-PV", "PDT",
            "Bl UniPpPsd...", "PSB", "Bl AvanSolidPrd...", "Solidaried", "Podemos", "Republican");

    @ParameterizedTest
    @CsvSource({
            "SOLIDARIEDADE, Solidaried",
            "REPUBLICANOS,  Republican",
            "PODE,          Podemos",
            "UNIÃO,         Bl UniPpPsd...",
            "PSD,           Bl UniPpPsd...",
            "AVANTE,        Bl AvanSolidPrd...",
            "PRD,           Bl AvanSolidPrd...",
            "PDT,           PDT"
    })
    void findsCaucusIn2025(String party, String caucus) {
        assertThat(CaucusResolution.partyCaucus(party, CAUCUSES_2025)).contains(caucus);
    }

    @ParameterizedTest
    @CsvSource({"PSDB", "MDB", "PL"})
    void shortAcronymDoesNotMatchSimilarChunk2025(String party) {
        assertThat(CaucusResolution.partyCaucus(party, CAUCUSES_2025)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"PDT", "SOLIDARIEDADE", "AVANTE"})
    void partyInTruncatedSegmentIsNotResolved(String party) {
        assertThat(CaucusResolution.partyCaucus(party, CAUCUSES)).isEmpty();
    }
}
