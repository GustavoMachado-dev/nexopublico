/*
 * Link permanente: o endereço que mostra o mesmo conteúdo amanhã. Várias páginas têm valores padrão que mudam
 * com o tempo (legislatura atual, ano mais recente); um link sem esses parâmetros, citado hoje, mostraria outro
 * conteúdo depois. Por isso o link permanente leva os parâmetros da URL atual mais os valores efetivos que a
 * página usou no lugar dos ausentes, em ordem alfabética.
 *
 * Usado na citação e nos gráficos incorporados. O endereço canônico (MetaPagina) é outra coisa: não tem
 * parâmetros, porque é o que os buscadores indexam.
 */

export type Effective = Record<string, string | number | null | undefined>;

/**
 * @param current    Parâmetros da URL atual; os que estão na URL têm precedência.
 * @param effective  Valores que a página usou no lugar dos parâmetros ausentes (ex.: { legislatura: 57 }).
 */
export function permalink(siteUrl: string, path: string, current: URLSearchParams, effective: Effective = {}): string {
  const parameters = new URLSearchParams();
  const keys = new Set([...current.keys(), ...Object.keys(effective)]);
  for (const key of [...keys].sort()) {
    const fromUrl = current.getAll(key).filter((v) => v !== "");
    const values = fromUrl.length > 0 ? fromUrl : [effective[key]].filter((v) => v != null && v !== "").map(String);
    for (const v of values) parameters.append(key, v);
  }
  const query = parameters.toString();
  return `${siteUrl}${path}${query ? `?${query}` : ""}`;
}
