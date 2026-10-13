package br.dev.gfmachado.nexopublico.application.mapping;

import br.dev.gfmachado.nexopublico.core.model.LancamentoCota;
import br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo.CotaArquivoRaw;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class CotaRawMapperTest {

    private static CotaArquivoRaw linha(String ideCadastro, String uf, String partido, String cnpj, String data,
                                        String valor, String url) {
        return new CotaArquivoRaw(ideCadastro, "Fulano de Tal", uf, partido, "COMBUSTÍVEIS E LUBRIFICANTES.",
                "Auto Posto Exemplo", cnpj, data, "123", valor, "0", valor, "7", "2024", "0", url);
    }

    @Test
    void converteLinhaDeDeputado() {
        LancamentoCota l = CotaRawMapper.toLancamento(linha("62881", "CE", "UNIÃO", "085.324.290/0013-1",
                "2024-02-07T00:00:00", "1148.7", "https://exemplo/1.pdf")).orElseThrow();

        assertThat(l.idCamaraDeputado()).isEqualTo(62881);
        assertThat(l.uf()).isEqualTo("CE");
        assertThat(l.siglaPartido()).isEqualTo("UNIÃO");
        assertThat(l.cnpjCpf()).isEqualTo("08532429000131");
        assertThat(l.dataDocumento()).isEqualTo(LocalDate.of(2024, 2, 7));
        assertThat(l.valorLiquido()).isEqualTo(114_870);
        assertThat(l.ano()).isEqualTo(2024);
        assertThat(l.mes()).isEqualTo(7);
    }

    @Test
    void lancamentoDeLiderancaEhIgnorado() {
        assertThat(CotaRawMapper.toLancamento(linha("", "NA", "", "1", "", "10", ""))).isEmpty();
    }

    @Test
    void camposVaziosViramNull() {
        LancamentoCota l = CotaRawMapper.toLancamento(linha("1", "NA", " ", "", "", "-35.12", "")).orElseThrow();
        assertThat(l.uf()).isNull();
        assertThat(l.siglaPartido()).isNull();
        assertThat(l.cnpjCpf()).isNull();
        assertThat(l.dataDocumento()).isNull();
        assertThat(l.urlDocumento()).isNull();
        assertThat(l.valorLiquido()).isEqualTo(-3_512);
    }

    @Test
    void centavosSemErroDePontoFlutuante() {
        assertThat(CotaRawMapper.centavos("0.1")).isEqualTo(10);
        assertThat(CotaRawMapper.centavos("184428")).isEqualTo(18_442_800);
        assertThat(CotaRawMapper.centavos("19.995")).isEqualTo(2_000);
    }
}
