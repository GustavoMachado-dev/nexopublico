package br.dev.gfmachado.nexopublico.core.exception;

/** O recurso pedido não existe no nosso banco. */
public class RecursoNaoEncontradoException extends RuntimeException {

    private final String recurso;
    private final Object id;

    public RecursoNaoEncontradoException(String recurso, Object id) {
        super("Não há " + recurso + " com id " + id);
        this.recurso = recurso;
        this.id = id;
    }

    public String recurso() { return recurso; }
    public Object id()      { return id; }
}
