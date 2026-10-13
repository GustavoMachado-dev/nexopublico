package br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Leitor de CSV no formato dos arquivos da Câmara: separador configurável, campos entre aspas,
 * aspas duplicadas ("") como escape e quebras de linha dentro de aspas. Lê um registro por vez.
 */
final class CsvLeitor {

    private final Reader reader;
    private final char separador;
    private int proximo = -2; // -2 = ainda não lido

    CsvLeitor(Reader reader, char separador) {
        this.reader = reader;
        this.separador = separador;
    }

    /** Próximo registro, ou null no fim do arquivo. */
    List<String> proximoRegistro() {
        int c = ler();
        if (c == -1) return null;

        List<String> campos = new ArrayList<>();
        StringBuilder campo = new StringBuilder();
        boolean entreAspas = false;

        while (true) {
            if (c == -1) {
                campos.add(campo.toString());
                return campos;
            }
            char ch = (char) c;
            if (entreAspas) {
                if (ch == '"') {
                    int seguinte = ler();
                    if (seguinte == '"') {
                        campo.append('"');
                    } else {
                        entreAspas = false;
                        c = seguinte;
                        continue;
                    }
                } else {
                    campo.append(ch);
                }
            } else if (ch == '"') {
                entreAspas = true;
            } else if (ch == separador) {
                campos.add(campo.toString());
                campo.setLength(0);
            } else if (ch == '\n' || ch == '\r') {
                if (ch == '\r') {
                    int seguinte = ler();
                    if (seguinte != '\n') devolver(seguinte);
                }
                campos.add(campo.toString());
                return campos;
            } else {
                campo.append(ch);
            }
            c = ler();
        }
    }

    private int ler() {
        if (proximo != -2) {
            int c = proximo;
            proximo = -2;
            return c;
        }
        try {
            return reader.read();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void devolver(int c) {
        proximo = c;
    }
}
