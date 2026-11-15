package br.dev.gfmachado.nexopublico.core.model;

/**
 * O que uma conta pode seguir para receber alertas (docs/spec-contas-ia-infra.md, 4.1).
 *
 *   DEPUTADO   votos nominais e proposições de autoria
 *   PROPOSICAO tramitações e votações da proposição
 *   TEMA       proposições apresentadas com o tema
 *   PLENARIO   votações nominais do Plenário
 */
public enum FollowTargetType {
    DEPUTADO, PROPOSICAO, TEMA, PLENARIO
}
