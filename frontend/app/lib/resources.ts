/** Display name of each dataset loaded from the Chamber (the `recurso` of `controle.carga`). */
export const RESOURCE_NAMES: Record<string, string> = {
  deputados: "Deputados",
  deputados_historico: "Histórico dos deputados",
  orgaos: "Órgãos",
  orgaos_deputados: "Membros dos órgãos",
  frentes: "Frentes parlamentares",
  frentes_deputados: "Membros das frentes",
  partidos: "Partidos",
  despesas: "Despesas da cota",
  proposicoes: "Proposições",
  proposicoes_autores: "Autores das proposições",
  proposicoes_temas: "Temas das proposições",
  proposicoes_tramitacoes: "Tramitações",
  eventos: "Eventos",
  eventos_orgaos: "Órgãos dos eventos",
  eventos_presenca: "Presenças em eventos",
  votacoes: "Votações",
  votacoes_votos: "Votos",
  votacoes_orientacoes: "Orientações de bancada",
  votacoes_objetos: "Objetos das votações",
  votacoes_proposicoes: "Proposições das votações",
};

export const resourceName = (resource: string) => RESOURCE_NAMES[resource] ?? resource;
