/*
 * Link permanente: o endereço que mostra o mesmo conteúdo amanhã. Várias páginas têm valores padrão que mudam
 * com o tempo (legislatura atual, ano mais recente); um link sem esses parâmetros, citado hoje, mostraria outro
 * conteúdo depois. Por isso o link permanente leva os parâmetros da URL atual mais os valores efetivos que a
 * página usou no lugar dos ausentes, em ordem alfabética.
 *
 * Usado na citação e nos gráficos incorporados. O endereço canônico (MetaPagina) é outra coisa: não tem
 * parâmetros, porque é o que os buscadores indexam.
 */

export type Efetivos = Record<string, string | number | null | undefined>;

/**
 * @param atuais    Parâmetros da URL atual; os que estão na URL têm precedência.
 * @param efetivos  Valores que a página usou no lugar dos parâmetros ausentes (ex.: { legislatura: 57 }).
 */
export function linkPermanente(siteUrl: string, caminho: string, atuais: URLSearchParams, efetivos: Efetivos = {}): string {
  const parametros = new URLSearchParams();
  const chaves = new Set([...atuais.keys(), ...Object.keys(efetivos)]);
  for (const chave of [...chaves].sort()) {
    const daUrl = atuais.getAll(chave).filter((v) => v !== "");
    const valores = daUrl.length > 0 ? daUrl : [efetivos[chave]].filter((v) => v != null && v !== "").map(String);
    for (const v of valores) parametros.append(chave, v);
  }
  const query = parametros.toString();
  return `${siteUrl}${caminho}${query ? `?${query}` : ""}`;
}
