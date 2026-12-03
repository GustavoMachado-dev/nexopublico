package br.dev.gfmachado.nexopublico;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * NexoDoc in the Java sources (the project's comment standard, nexopublico-frontend/docs/padrao-documentacao.md,
 * section 6). A comment stands on its own line above what it explains: {@code //} for a step, Javadoc above a
 * declaration. There are no comments at the end of a code line, no {@code /* *}{@code /} blocks, and every
 * top-level type has a Javadoc.
 *
 * <p>The scanner skips string literals, char literals and text blocks, so {@code //} inside them does not count.
 */
class DocumentationConventionTest {

    private static final List<Path> SOURCES = List.of(Path.of("src/main/java"), Path.of("src/test/java"));

    private static final Pattern TOP_LEVEL_TYPE = Pattern.compile(
            "^(?:public\\s+)?(?:(?:abstract|final|sealed|non-sealed|static)\\s+)*(?:class|interface|record|enum|@interface)\\s+\\w+",
            Pattern.MULTILINE);

    @Test
    void commentsStandOnTheirOwnLine() {
        List<String> violations = new ArrayList<>();
        for (Path file : javaFiles(SOURCES)) {
            for (Comment comment : comments(read(file))) {
                if (comment.afterCode()) violations.add(file + ":" + comment.line() + " comment at the end of a code line");
                else if (comment.kind() == Kind.BLOCK) violations.add(file + ":" + comment.line() + " block comment (use // or Javadoc)");
            }
        }
        assertThat(violations).as("Move each comment to its own line above the code it explains").isEmpty();
    }

    @Test
    void topLevelTypesHaveJavadoc() {
        List<String> violations = new ArrayList<>();
        for (Path file : javaFiles(List.of(Path.of("src/main/java")))) {
            String source = read(file);
            Matcher type = TOP_LEVEL_TYPE.matcher(source);
            if (type.find() && !documented(source.substring(0, type.start()))) violations.add(file + " " + type.group());
        }
        assertThat(violations).as("Every top-level type opens with a Javadoc summary").isEmpty();
    }

    /** Whether a Javadoc closes right above the type, past its annotations and the line comments between them. */
    private static boolean documented(String beforeType) {
        String[] lines = beforeType.split("\n");
        for (int i = lines.length - 1; i >= 0; i--) {
            String line = lines[i].stripTrailing();
            if (line.endsWith("*/")) return true;
            boolean annotationPart = line.startsWith("@") || line.startsWith(" ") || line.startsWith(")") || line.startsWith("//");
            if (!annotationPart || line.isBlank()) return false;
        }
        return false;
    }

    // ---------------------------------------------------------------- scanner

    private enum Kind { LINE, BLOCK, JAVADOC }

    private record Comment(Kind kind, int line, boolean afterCode) {}

    /** The comments of a source file, skipping literals; {@code afterCode} when code precedes them on their line. */
    static List<Comment> comments(String source) {
        List<Comment> found = new ArrayList<>();
        int line = 1;
        boolean codeOnLine = false;
        for (int i = 0; i < source.length(); ) {
            char c = source.charAt(i);
            if (c == '\n') {
                line++;
                codeOnLine = false;
                i++;
            } else if (source.startsWith("\"\"\"", i)) {
                int end = source.indexOf("\"\"\"", i + 3) + 3;
                line += count(source, i, end);
                codeOnLine = true;
                i = end;
            } else if (c == '"' || c == '\'') {
                int j = i + 1;
                while (j < source.length() && source.charAt(j) != c) j += source.charAt(j) == '\\' ? 2 : 1;
                codeOnLine = true;
                i = j + 1;
            } else if (source.startsWith("/*", i)) {
                int end = source.indexOf("*/", i + 2) + 2;
                boolean javadoc = source.startsWith("/**", i) && !source.startsWith("/**/", i);
                found.add(new Comment(javadoc ? Kind.JAVADOC : Kind.BLOCK, line, codeOnLine));
                line += count(source, i, end);
                i = end;
            } else if (source.startsWith("//", i)) {
                found.add(new Comment(Kind.LINE, line, codeOnLine));
                int end = source.indexOf('\n', i);
                i = end < 0 ? source.length() : end;
            } else {
                if (!Character.isWhitespace(c)) codeOnLine = true;
                i++;
            }
        }
        return found;
    }

    private static int count(String source, int from, int to) {
        return (int) source.substring(from, to).chars().filter(ch -> ch == '\n').count();
    }

    private static List<Path> javaFiles(List<Path> roots) {
        return roots.stream().flatMap(root -> {
            try (Stream<Path> files = Files.walk(root)) {
                return files.filter(f -> f.toString().endsWith(".java")).toList().stream();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }).filter(f -> !f.getFileName().toString().equals("package-info.java")).toList();
    }

    private static String read(Path file) {
        try {
            return Files.readString(file).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
