package br.dev.gfmachado.nexopublico.core.model;

/**
 * What an account can follow to receive alerts (docs/spec-contas-ia-infra.md, 4.1).
 *
 *   DEPUTADO   roll-call votes and authored legislative proposals
 *   PROPOSICAO processing steps and voting events of the proposal
 *   TEMA       legislative proposals introduced with the topic
 *   PLENARIO   roll-call voting events in the Plenary
 */
public enum FollowTargetType {
    DEPUTADO, PROPOSICAO, TEMA, PLENARIO
}
