/** Configuração do frontend por variáveis de ambiente (lida só no servidor). */
export const config = {
  /** Endereço público da API, para os links do Swagger e do OpenAPI. */
  apiPublica: (process.env.NEXO_API_PUBLICA_URL ?? process.env.NEXO_API_URL ?? "http://localhost:8080").replace(/\/$/, ""),
  /** Repositório do projeto (o link some se não estiver definido). */
  repositorio: process.env.NEXO_REPOSITORIO_URL || null,
};
