import { escapeXml } from "./xml";

/*
 * Feeds Atom 1.0 (RFC 4287). Os ids são URIs tag: (RFC 4151) com a data em que os feeds foram publicados pela
 * primeira vez, fixa no código: o id de uma entrada nunca muda, mesmo que o domínio mude depois.
 */

export const DATE_TAG = "2026-10-21";

export type AtomEntry = {
  /** Parte específica do id ("votacao/2589598-15"). */
  id: string;
  titulo: string;
  /** URL absoluta da página da entrada. */
  link: string;
  /** Data (AAAA-MM-DD) ou instante ISO. */
  atualizado: string;
  conteudo: string;
  categoria?: string;
};

export type AtomFeed = {
  id: string;
  titulo: string;
  subtitulo: string;
  /** URL absoluta do próprio feed. */
  self: string;
  /** URL absoluta da página correspondente no site. */
  pagina: string;
  entradas: AtomEntry[];
};

/**
 * RFC 3339. Data sem hora vira meia-noite no horário de Brasília; data e hora sem fuso (como a Câmara publica)
 * são horário de Brasília. Instante com fuso fica como está, em UTC.
 */
export function rfc3339Instant(value: string): string {
  if (/^\d{4}-\d{2}-\d{2}$/.test(value)) return `${value}T00:00:00-03:00`;
  const local = /^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2})(:\d{2})?(\.\d+)?$/.exec(value);
  if (local) return `${local[1]}${local[2] ?? ":00"}-03:00`;
  return new Date(value).toISOString();
}

export function idTag(domain: string, part: string): string {
  return `tag:${domain},${DATE_TAG}:${part}`;
}

export function generateAtom(feed: AtomFeed, domain: string): string {
  const arrivals = [...feed.entradas].sort((a, b) => rfc3339Instant(b.atualizado).localeCompare(rfc3339Instant(a.atualizado)));
  const updated = arrivals[0] ? rfc3339Instant(arrivals[0].atualizado) : `${DATE_TAG}T00:00:00-03:00`;
  const x = escapeXml;
  const items = arrivals.map((e) =>
    [
      "  <entry>",
      `    <id>${x(idTag(domain, e.id))}</id>`,
      `    <title>${x(e.titulo)}</title>`,
      `    <link rel="alternate" type="text/html" href="${x(e.link)}"/>`,
      `    <updated>${rfc3339Instant(e.atualizado)}</updated>`,
      e.categoria ? `    <category term="${x(e.categoria)}"/>` : null,
      `    <content type="text">${x(e.conteudo)}</content>`,
      "  </entry>",
    ]
      .filter((l) => l != null)
      .join("\n"),
  );
  return [
    '<?xml version="1.0" encoding="utf-8"?>',
    '<feed xmlns="http://www.w3.org/2005/Atom" xml:lang="pt-BR">',
    `  <id>${x(idTag(domain, feed.id))}</id>`,
    `  <title>${x(feed.titulo)}</title>`,
    `  <subtitle>${x(feed.subtitulo)}</subtitle>`,
    `  <link rel="self" type="application/atom+xml" href="${x(feed.self)}"/>`,
    `  <link rel="alternate" type="text/html" href="${x(feed.pagina)}"/>`,
    `  <updated>${updated}</updated>`,
    "  <author><name>NexoPúblico</name></author>",
    "  <rights>Dados da Câmara dos Deputados. Textos do NexoPúblico sob CC BY 4.0.</rights>",
    ...items,
    "</feed>",
    "",
  ].join("\n");
}
