package br.dev.gfmachado.nexopublico.application.usecases.contracts;

/**
 * Contract of every use case: one operation, one class. See docs/arquitetura.md, section 3.3.
 *
 * @param <E> input (DTO)
 * @param <S> output (DTO)
 */
@FunctionalInterface
public interface Usecase<E, S> {

    /** Runs the operation with its input. */
    S execute(E entry);
}
