import type { ReactNode } from "react";
import { useRouteLoaderData } from "react-router";
import type { loader as rootLoader } from "~/root";
import { instant } from "~/lib/formato";
import { permalink, type Effective } from "~/lib/link-permanente";
import { CopyText } from "./ui";

/**
 * Chart displayed inside another site (/incorporar/*): title, period, the chart, the caveat and the source with a
 * link to the full page. Links open in a new tab, outside the iframe.
 */
export function EmbeddedFrame({
  titulo: title,
  periodo: period,
  pagina: page,
  ressalva: caveat,
  children,
}: {
  titulo: string;
  periodo: string;
  /** Path of the full page on the site, with its parameters. */
  pagina: string;
  ressalva?: string;
  children: ReactNode;
}) {
  const root = useRouteLoaderData<typeof rootLoader>("root");
  const site = root?.siteUrl ?? "";
  return (
    <figure className="cartao m-0 p-4">
      <div className="mb-3 flex items-start justify-between gap-3">
        <div className="min-w-0">
          <h1 className="text-base font-semibold text-balance">{title}</h1>
          <p className="suave text-xs">{period}</p>
        </div>
        <a href={`${site}/`} target="_blank" rel="noopener" className="shrink-0 text-xs font-semibold text-destaque-700 dark:text-destaque-300">
          NexoPúblico
        </a>
      </div>
      {children}
      {caveat && <p className="suave mt-3 text-xs">{caveat}</p>}
      <figcaption className="suave mt-3 border-t border-slate-200 pt-2 text-xs dark:border-slate-700">
        Fonte: Câmara dos Deputados · NexoPúblico · dados de {instant(root?.atualizadoEm)} ·{" "}
        <a href={`${site}${page}`} target="_blank" rel="noopener" className="link">
          Ver página completa
        </a>
      </figcaption>
    </figure>
  );
}

/**
 * "Incorporar este gráfico" (embed this chart) control: the <iframe> code and, optionally, the script that fits the
 * height to the content (the embedded page sends its height via postMessage). Inside <details>: without JavaScript,
 * the code can be selected by hand.
 *
 * @param caminho  Path of the embed page (/incorporar/...).
 * @param efetivos Parameters that pin the content (e.g. { ano: 2025 }), as in the permalink.
 */
export function Embed({ caminho: path, efetivos: effective, titulo: title, altura: height }: { caminho: string; efetivos?: Effective; titulo: string; altura: number }) {
  const site = useRouteLoaderData<typeof rootLoader>("root")?.siteUrl;
  if (!site) return null;
  const url = permalink(site, path, new URLSearchParams(), effective);
  const code =
    `<iframe src="${url}" title="${title.replace(/"/g, "&quot;")}" width="100%" height="${height}" style="border:0" loading="lazy"></iframe>\n` +
    `<script>addEventListener("message",function(e){if(e.origin!=="${site}"||!e.data||e.data.tipo!=="nexopublico:altura")return;` +
    `document.querySelectorAll("iframe").forEach(function(f){if(f.contentWindow===e.source)f.style.height=e.data.altura+"px"})})</script>`;
  return (
    <details className="mt-3 text-sm">
      <summary className="cursor-pointer text-xs font-medium">Incorporar este gráfico</summary>
      <div className="mt-2 space-y-2">
        <p className="suave text-xs">
          Cole o código numa página: o gráfico mostra os dados atuais, a fonte e um link para esta página. A segunda linha (opcional)
          ajusta a altura ao conteúdo. O tema segue o do leitor; para fixá-lo, acrescente ?tema=claro ou ?tema=escuro ao endereço
          (escuro só em páginas de fundo escuro). Licença CC BY 4.0, com atribuição ao NexoPúblico e à Câmara dos Deputados.
        </p>
        <textarea readOnly rows={4} value={code} className="campo w-full font-mono text-xs" aria-label="Código para incorporar" />
        <div className="flex flex-wrap gap-2">
          <CopyText valor={code} texto="Copiar código" copiado="Copiado" className="botao text-xs" />
          <a href={url} target="_blank" rel="noopener" className="botao text-xs">
            Ver o gráfico incorporado
          </a>
        </div>
      </div>
    </details>
  );
}
