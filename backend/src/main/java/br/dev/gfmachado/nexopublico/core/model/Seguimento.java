package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * Um item seguido por uma conta (conta.seguimento).
 *
 * @param alvo  Id da Câmara do deputado, da proposição ou do tema; vazio no Plenário.
 * @param nome  Nome para exibir (deputado, "PL 1/2024", tema, "Votações do Plenário").
 * @param marcaVotacao    Maior core.votacao.id já avisado.
 * @param marcaProposicao Maior core.proposicao.id já avisado.
 * @param marcaTramitacao Maior sequência de tramitação já avisada (proposição seguida).
 */
public record Seguimento(long usuarioId, TipoSeguimento tipo, String alvo, String nome, OffsetDateTime criadoEm,
                         int marcaVotacao, int marcaProposicao, int marcaTramitacao) {}
