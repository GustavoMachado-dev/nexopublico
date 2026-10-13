package br.dev.gfmachado.nexopublico.application.usecases.contracts;

/**
 * Contrato de todo caso de uso: uma operação, uma classe. Ver docs/arquitetura.md, seção 3.3.
 *
 * @param <E> Entrada (DTO).
 * @param <S> Saída (DTO).
 */
@FunctionalInterface
public interface Usecase<E, S> {

    S executar(E entrada);
}
