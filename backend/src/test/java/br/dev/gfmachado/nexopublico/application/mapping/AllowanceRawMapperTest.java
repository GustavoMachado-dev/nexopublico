package br.dev.gfmachado.nexopublico.application.mapping;

import br.dev.gfmachado.nexopublico.core.model.AllowanceEntry;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.CotaArquivoRaw;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class AllowanceRawMapperTest {

    private static CotaArquivoRaw line(String ideCadastro, String stateCode, String party, String cnpj, String date,
                                        String value, String url) {
        return new CotaArquivoRaw(ideCadastro, "Fulano de Tal", stateCode, party, "COMBUSTÍVEIS E LUBRIFICANTES.",
                "Auto Posto Exemplo", cnpj, date, "123", value, "0", value, "7", "2024", "0", url);
    }

    @Test
    void convertsDeputyRow() {
        AllowanceEntry l = AllowanceRawMapper.toEntry(line("62881", "CE", "UNIÃO", "085.324.290/0013-1",
                "2024-02-07T00:00:00", "1148.7", "https://exemplo/1.pdf")).orElseThrow();

        assertThat(l.deputyChamberId()).isEqualTo(62881);
        assertThat(l.stateCode()).isEqualTo("CE");
        assertThat(l.partyAcronym()).isEqualTo("UNIÃO");
        assertThat(l.cnpjCpf()).isEqualTo("08532429000131");
        assertThat(l.documentDate()).isEqualTo(LocalDate.of(2024, 2, 7));
        assertThat(l.netAmount()).isEqualTo(114_870);
        assertThat(l.year()).isEqualTo(2024);
        assertThat(l.month()).isEqualTo(7);
    }

    @Test
    void leadershipEntryIsIgnored() {
        assertThat(AllowanceRawMapper.toEntry(line("", "NA", "", "1", "", "10", ""))).isEmpty();
    }

    @Test
    void emptyFieldsBecomeNull() {
        AllowanceEntry l = AllowanceRawMapper.toEntry(line("1", "NA", " ", "", "", "-35.12", "")).orElseThrow();
        assertThat(l.stateCode()).isNull();
        assertThat(l.partyAcronym()).isNull();
        assertThat(l.cnpjCpf()).isNull();
        assertThat(l.documentDate()).isNull();
        assertThat(l.documentUrl()).isNull();
        assertThat(l.netAmount()).isEqualTo(-3_512);
    }

    @Test
    void centsWithoutFloatingPointError() {
        assertThat(AllowanceRawMapper.cents("0.1")).isEqualTo(10);
        assertThat(AllowanceRawMapper.cents("184428")).isEqualTo(18_442_800);
        assertThat(AllowanceRawMapper.cents("19.995")).isEqualTo(2_000);
    }
}
