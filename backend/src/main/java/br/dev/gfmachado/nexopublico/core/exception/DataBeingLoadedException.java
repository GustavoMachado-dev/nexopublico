package br.dev.gfmachado.nexopublico.core.exception;

/** O recurso não está no banco, mas a busca na Câmara foi solicitada; tente de novo em instantes. */
public class DataBeingLoadedException extends RuntimeException {

    private final String recurso;
    private final Object id;

    public DataBeingLoadedException(String recurso, Object id) {
        super("Os dados de " + recurso + " " + id + " estão sendo carregados da Câmara");
        this.recurso = recurso;
        this.id = id;
    }

    public String recurso() { return recurso; }
    public Object id()      { return id; }
}
