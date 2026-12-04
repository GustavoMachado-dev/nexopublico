/**
 * Embedding: the frame of a chart shown inside another site and the panel that hands out the iframe code.
 *
 * @module ~/components/embed
 * @layer presentation
 */
import type { ReactNode } from "react";
import { useRouteLoaderData } from "react-router";
import type { loader as rootLoader } from "~/root";
import { instant } from "~/lib/format";
import { permalink, type Effective } from "~/lib/permalink";
import { CopyText } from "./ui";

interface EmbeddedFrameProps {
  title: string;
  period: string;
  /** Path of the full page on the site, with its parameters. */
  page: string;
  caveat?: string;
  children: ReactNode;
}

/**
 * Chart displayed inside another site (/incorporar/*): title, period, the chart, the caveat and the source with a
 * link to the full page. Links open in a new tab, outside the iframe.
 */
export function EmbeddedFrame({ title, period, page, caveat, children }: EmbeddedFrameProps) {
  const root = useRouteLoaderData<typeof rootLoader>("root");
  const site = root?.siteUrl ?? "";

  return (
    <figure className="card m-0 p-4">
      <div className="mb-3 flex items-start justify-between gap-3">
        <div className="min-w-0">
          <h1 className="text-base font-semibold text-balance">{title}</h1>
          <p className="muted text-xs">{period}</p>
        </div>
        <a href={`${site}/`} target="_blank" rel="noopener" className="shrink-0 text-xs font-semibold text-accent-700 dark:text-accent-300">
          NexoPúblico
        </a>
      </div>
      {children}
      {caveat && <p className="muted mt-3 text-xs">{caveat}</p>}
      <figcaption className="muted mt-3 border-t border-slate-200 pt-2 text-xs dark:border-slate-700">
        Fonte: Câmara dos Deputados · NexoPúblico · dados de {instant(root?.updatedAt)} ·{" "}
        <a href={`${site}${page}`} target="_blank" rel="noopener" className="link">
          Ver página completa
        </a>
      </figcaption>
    </figure>
  );
}

interface EmbedProps {
  path: string;
  effective?: Effective;
  title: string;
  height: number;
}

/**
 * "Incorporar este gráfico" (embed this chart) control: the <iframe> code and, optionally, the script that fits the
 * height to the content (the embedded page sends its height via postMessage). Inside <details>: without JavaScript,
 * the code can be selected by hand.
 *
 * @param path - Path of the embed page (/incorporar/...).
 * @param effective - Parameters that pin the content (e.g. { ano: 2025 }), as in the permalink.
 */
export function Embed({ path, effective, title, height }: EmbedProps) {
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
        <p className="muted text-xs">
          Cole o código numa página: o gráfico mostra os dados atuais, a fonte e um link para esta página. A segunda linha (opcional) ajusta a altura
          ao conteúdo. O tema segue o do leitor; para fixá-lo, acrescente ?tema=claro ou ?tema=escuro ao endereço (escuro só em páginas de fundo
          escuro). Licença CC BY 4.0, com atribuição ao NexoPúblico e à Câmara dos Deputados.
        </p>
        <textarea readOnly rows={4} value={code} className="field w-full font-mono text-xs" aria-label="Código para incorporar" />
        <div className="flex flex-wrap gap-2">
          <CopyText value={code} text="Copiar código" copied="Copiado" className="btn text-xs" />
          <a href={url} target="_blank" rel="noopener" className="btn text-xs">
            Ver o gráfico incorporado
          </a>
        </div>
      </div>
    </details>
  );
}
