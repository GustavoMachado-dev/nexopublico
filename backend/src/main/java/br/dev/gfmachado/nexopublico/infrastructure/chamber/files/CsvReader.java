package br.dev.gfmachado.nexopublico.infrastructure.chamber.files;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

/**
 * CSV reader for the Chamber's file format: configurable separator, quoted fields,
 * doubled quotes ("") as escape and line breaks inside quotes. Reads one record at a time.
 */
final class CsvReader {

    private final Reader reader;
    private final char separator;
    /** -2 = not read yet. */
    private int pushedBack = -2;

    CsvReader(Reader reader, char separator) {
        this.reader = reader;
        this.separator = separator;
    }

    /** Next record, or null at the end of the file. */
    List<String> nextRecord() {
        int c = read();
        if (c == -1) return null;

        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;

        while (true) {
            if (c == -1) {
                fields.add(field.toString());
                return fields;
            }
            char ch = (char) c;
            if (quoted) {
                if (ch == '"') {
                    int following = read();
                    if (following == '"') {
                        field.append('"');
                    } else {
                        quoted = false;
                        c = following;
                        continue;
                    }
                } else {
                    field.append(ch);
                }
            } else if (ch == '"') {
                quoted = true;
            } else if (ch == separator) {
                fields.add(field.toString());
                field.setLength(0);
            } else if (ch == '\n' || ch == '\r') {
                if (ch == '\r') {
                    int following = read();
                    if (following != '\n') giveBack(following);
                }
                fields.add(field.toString());
                return fields;
            } else {
                field.append(ch);
            }
            c = read();
        }
    }

    private int read() {
        if (pushedBack != -2) {
            int c = pushedBack;
            pushedBack = -2;
            return c;
        }
        try {
            return reader.read();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void giveBack(int c) {
        pushedBack = c;
    }
}
