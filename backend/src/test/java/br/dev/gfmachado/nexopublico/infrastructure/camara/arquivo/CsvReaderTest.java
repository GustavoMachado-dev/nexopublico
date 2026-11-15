package br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo;

import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvReaderTest {

    @Test
    void leCamposComAspasSeparadorEscapeEQuebraDeLinha() {
        String csv = "\"a\";\"b;c\";\"diz \"\"oi\"\"\"\r\n"
                   + "\"linha\nquebrada\";;fim\n";
        CsvReader leitor = new CsvReader(new StringReader(csv), ';');

        assertThat(leitor.proximoRegistro()).containsExactly("a", "b;c", "diz \"oi\"");
        assertThat(leitor.proximoRegistro()).containsExactly("linha\nquebrada", "", "fim");
        assertThat(leitor.proximoRegistro()).isNull();
    }

    @Test
    void ultimaLinhaSemQuebraDeLinha() {
        CsvReader leitor = new CsvReader(new StringReader("x;y"), ';');
        assertThat(leitor.proximoRegistro()).isEqualTo(List.of("x", "y"));
        assertThat(leitor.proximoRegistro()).isNull();
    }
}
