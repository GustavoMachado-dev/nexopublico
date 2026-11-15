package br.dev.gfmachado.nexopublico.infrastructure.chamber.files;

import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvReaderTest {

    @Test
    void readsFieldsWithQuotesSeparatorEscapeAndLineBreak() {
        String csv = "\"a\";\"b;c\";\"diz \"\"oi\"\"\"\r\n"
                   + "\"linha\nquebrada\";;fim\n";
        CsvReader reader = new CsvReader(new StringReader(csv), ';');

        assertThat(reader.nextRecord()).containsExactly("a", "b;c", "diz \"oi\"");
        assertThat(reader.nextRecord()).containsExactly("linha\nquebrada", "", "fim");
        assertThat(reader.nextRecord()).isNull();
    }

    @Test
    void lastLineWithoutLineBreak() {
        CsvReader reader = new CsvReader(new StringReader("x;y"), ';');
        assertThat(reader.nextRecord()).isEqualTo(List.of("x", "y"));
        assertThat(reader.nextRecord()).isNull();
    }
}
