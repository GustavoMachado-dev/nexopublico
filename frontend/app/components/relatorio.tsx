import type { ReactNode } from "react";
import { Link } from "react-router";
import ReactMarkdown, { type Components } from "react-markdown";
import remarkGfm from "remark-gfm";
import { IconeFaisca } from "./icones";

/*
 * Texto de relatório gerado por modelo de linguagem: tratado como não confiável (docs/spec-contas-ia-infra.md,
 * 6.8). Markdown sem HTML bruto (skipHtml), sem imagens (nenhuma requisição a origens externas), links só http(s),
 * abertos em outra aba sem enviar a origem.
 */

const so = (url: string) => (/^https?:\/\//i.test(url) ? url : "");

const COMPONENTES: Components = {
  h1: ({ children }) => <h2 className="mt-6 mb-2 text-xl font-semibold tracking-tight first:mt-0">{children}</h2>,
  h2: ({ children }) => <h3 className="mt-6 mb-2 text-lg font-semibold tracking-tight first:mt-0">{children}</h3>,
  h3: ({ children }) => <h4 className="mt-5 mb-1.5 font-semibold first:mt-0">{children}</h4>,
  h4: ({ children }) => <h5 className="mt-4 mb-1 font-semibold first:mt-0">{children}</h5>,
  p: ({ children }) => <p className="my-3 leading-relaxed text-pretty">{children}</p>,
  ul: ({ children }) => <ul className="my-3 list-disc space-y-1 pl-6">{children}</ul>,
  ol: ({ children }) => <ol className="my-3 list-decimal space-y-1 pl-6">{children}</ol>,
  blockquote: ({ children }) => <blockquote className="suave my-3 border-l-4 border-slate-300 pl-4 text-sm dark:border-slate-700">{children}</blockquote>,
  code: ({ children }) => <code className="rounded bg-slate-100 px-1 py-0.5 text-[0.9em] dark:bg-slate-800">{children}</code>,
  pre: ({ children }) => <pre className="my-3 overflow-x-auto rounded-lg bg-slate-100 p-3 text-sm dark:bg-slate-800">{children}</pre>,
  table: ({ children }) => (
    <div className="my-4 overflow-x-auto">
      <table className="w-full border-collapse text-sm tabular-nums">{children}</table>
    </div>
  ),
  th: ({ children }) => <th className="border-b border-slate-300 px-2 py-1.5 text-left font-semibold dark:border-slate-700">{children}</th>,
  td: ({ children }) => <td className="border-b border-slate-200 px-2 py-1.5 align-top dark:border-slate-700">{children}</td>,
  hr: () => <hr className="my-6 border-slate-200 dark:border-slate-700" />,
  a: ({ href, children }) =>
    href ? (
      <a href={href} target="_blank" rel="noopener noreferrer nofollow" className="link">
        {children}
      </a>
    ) : (
      <>{children}</>
    ),
};

export function TextoRelatorio({ markdown, rodape }: { markdown: string; rodape?: ReactNode }) {
  return (
    <div className="text-[0.95rem]">
      <ReactMarkdown remarkPlugins={[remarkGfm]} skipHtml disallowedElements={["img"]} unwrapDisallowed urlTransform={so} components={COMPONENTES}>
        {markdown}
      </ReactMarkdown>
      {rodape}
    </div>
  );
}

/**
 * Link para gerar um relatório com IA já com os dados da página (chaves de lib/relatorio/recortes). Recarrega o
 * documento: a página de relatórios tem uma CSP própria.
 */
export function LinkRelatorio({ recortes }: { recortes: string[] }) {
  const busca = recortes.map((r) => `recorte=${encodeURIComponent(r)}`).join("&");
  return (
    <Link to={`/relatorios?${busca}`} reloadDocument className="botao" title="Gerar um relatório com estes dados usando a sua chave da Anthropic.">
      <IconeFaisca /> Relatório com IA
    </Link>
  );
}
