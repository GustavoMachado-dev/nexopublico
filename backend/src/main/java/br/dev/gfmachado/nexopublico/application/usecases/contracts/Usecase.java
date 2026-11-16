package br.dev.gfmachado.nexopublico.application.usecases.contracts;

/**
 * Contract of every use case: one operation, one class. See docs/arquitetura.md, section 3.3.
 *
 * @param <E> Input (DTO).
 * @param <S> Output (DTO).
 */
@FunctionalInterface
public interface Usecase<E, S> {

    S execute(E entry);
}
