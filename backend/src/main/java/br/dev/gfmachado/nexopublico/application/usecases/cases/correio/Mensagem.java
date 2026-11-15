package br.dev.gfmachado.nexopublico.application.usecases.cases.correio;

import java.util.List;

/**
 * Conteúdo de um e-mail em blocos. O mesmo conteúdo vira texto simples ({@link #texto()}) e HTML com a identidade
 * visual do site ({@link ModeloEmail#html}); os dois vão juntos (multipart/alternative), e o cliente de e-mail mostra
 * o que souber exibir.
 *
 * @param assunto Assunto.
 * @param blocos  Corpo, na ordem.
 * @param rodape  Rodapé, em letra menor.
 */
public record Mensagem(String assunto, List<Bloco> blocos, List<Bloco> rodape) {

    /** Partes do corpo e do rodapé. */
    public sealed interface Bloco {}

    /** Parágrafo. */
    public record Paragrafo(String texto) implements Bloco {}

    /** Código de confirmação, em destaque. */
    public record Codigo(String codigo) implements Bloco {}

    /** Botão (no texto simples, o rótulo seguido do endereço). */
    public record Botao(String rotulo, String url) implements Bloco {}

    /** Título de seção. */
    public record Titulo(String texto) implements Bloco {}

    /** Item datado com link (novidades dos alertas). */
    public record Item(String data, String texto, String url) implements Bloco {}

    /** Link em linha: rótulo e endereço. */
    public record Link(String rotulo, String url) implements Bloco {}

    /** Texto simples: blocos separados por linha em branco, rodapé depois de um travessão. */
    public String texto() {
        StringBuilder t = new StringBuilder();
        for (Bloco b : blocos) {
            if (!t.isEmpty()) t.append(b instanceof Item ? "\n" : "\n\n");
            t.append(textoDe(b));
        }
        if (!rodape.isEmpty()) {
            t.append("\n\n—");
            for (Bloco b : rodape) t.append("\n").append(textoDe(b));
        }
        return t.toString();
    }

    /** Um bloco em texto simples. */
    public static String textoDe(Bloco b) {
        return switch (b) {
            case Paragrafo p -> p.texto();
            case Codigo c -> "    " + c.codigo();
            case Botao bt -> bt.rotulo() + ": " + bt.url();
            case Titulo ti -> ti.texto();
            case Item i -> "  - " + i.data() + " · " + i.texto() + "\n    " + i.url();
            case Link l -> l.rotulo() + ": " + l.url();
        };
    }
}
