import { escapeXml } from "./xml";

/*
 * Atom 1.0 feeds (RFC 4287). Ids are tag: URIs (RFC 4151) with the date the feeds were first published, fixed in
 * the code: an entry's id never changes, even if the domain changes later.
 */

export const DATE_TAG = "2026-10-21";

export type AtomEntry = {
  /** Specific part of the id ("votacao/2589598-15"). */
  id: string;
  titulo: string;
  /** Absolute URL of the entry's page. */
  link: string;
  /** Date (YYYY-MM-DD) or ISO instant. */
  atualizado: string;
  conteudo: string;
  categoria?: string;
};

export type AtomFeed = {
  id: string;
  titulo: string;
  subtitulo: string;
  /** Absolute URL of the feed itself. */
  self: string;
  /** Absolute URL of the corresponding page on the site. */
  pagina: string;
  entradas: AtomEntry[];
};

/**
 * RFC 3339. A date without time becomes midnight in Brasília time; date and time without a time zone (as the
 * Chamber publishes them) are Brasília time. An instant with a time zone stays as is, in UTC.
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
