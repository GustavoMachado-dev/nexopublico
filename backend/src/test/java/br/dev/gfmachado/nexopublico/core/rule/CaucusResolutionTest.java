package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Bancadas reais de uma votação do Plenário em 2024. */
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
    void findsCaucus(String partido, String bancada) {
        assertThat(CaucusResolution.partyCaucus(partido, CAUCUSES)).contains(bancada);
    }

    /** Bancadas reais de 2025: blocos novos e nomes truncados ou por extenso. */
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
    void findsCaucusIn2025(String partido, String bancada) {
        assertThat(CaucusResolution.partyCaucus(partido, CAUCUSES_2025)).contains(bancada);
    }

    @ParameterizedTest
    @CsvSource({"PSDB", "MDB", "PL"})
    void shortAcronymDoesNotMatchSimilarChunk2025(String partido) {
        assertThat(CaucusResolution.partyCaucus(partido, CAUCUSES_2025)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"PDT", "SOLIDARIEDADE", "AVANTE"})
    void partyInTruncatedSegmentIsNotResolved(String partido) {
        assertThat(CaucusResolution.partyCaucus(partido, CAUCUSES)).isEmpty();
    }
}
