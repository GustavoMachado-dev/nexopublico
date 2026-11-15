package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * Um item seguido por uma conta (conta.seguimento).
 *
 * @param target  Id da Câmara do deputado, da proposição ou do tema; vazio no Plenário.
 * @param name  Nome para exibir (deputado, "PL 1/2024", tema, "Votações do Plenário").
 * @param votingMark    Maior core.votacao.id já avisado.
 * @param proposalMark Maior core.proposicao.id já avisado.
 * @param proceedingMark Maior sequência de tramitação já avisada (proposição seguida).
 */
public record Follow(long userId, FollowTargetType kind, String target, String name, OffsetDateTime createdOn,
                         int votingMark, int proposalMark, int proceedingMark) {}
