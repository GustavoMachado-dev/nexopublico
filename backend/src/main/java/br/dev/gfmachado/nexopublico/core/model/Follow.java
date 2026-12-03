package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * An item followed by an account ({@code conta.seguimento}).
 *
 * @param target  Chamber id of the deputy, legislative proposal or topic; empty for the Plenary.
 * @param name  Display name (deputy, "PL 1/2024", topic, "Votações do Plenário").
 * @param votingMark    Highest {@code core.votacao.id} already notified.
 * @param proposalMark Highest {@code core.proposicao.id} already notified.
 * @param proceedingMark Highest processing step sequence already notified (followed proposal).
 * @param sex    The deputy's sex as the Chamber publishes it ("M" or "F"); null for the other kinds.
 */
public record Follow(long userId, FollowTargetType kind, String target, String name, OffsetDateTime createdOn,
                         int votingMark, int proposalMark, int proceedingMark, String sex) {}
