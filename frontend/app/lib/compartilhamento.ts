import { data, moeda, numero, percentual } from "./formato";
import type { Perfil } from "~/types/deputados";
import type { FornecedorDetalhe } from "~/types/gastos";
import type { FrenteDetalhe } from "~/types/frentes";
import type { OrgaoDetalhe } from "~/types/orgaos";
import type { PartidoDetalhe } from "~/types/partidos";
import type { ProposicaoDetalhe } from "~/types/proposicoes";
import type { VotacaoDetalhe } from "~/types/votacoes";

/*
 * Conteúdo das prévias de compartilhamento (imagem Open Graph, descrição e texto alternativo) de cada tipo de
 * página. Os mesmos fatos da página, com unidade, período e a mediana como referência quando houver; nenhum
 * texto avalia. Funções puras: a imagem é montada em lib/imagem.server.tsx.
 */

export type LinhaPrevia = { rotulo: string; valor: string; referencia?: string };

export type Previa = {
  /** Linha acima do título: tipo de página e período. */
  sobretitulo: string;
  titulo: string;
  /** Parágrafo opcional (ementa, descrição da seção). */
  texto?: string;
  linhas: LinhaPrevia[];
};

/** Corta no limite, numa fronteira de palavra, com reticências. */
export function cortar(texto: string, maximo: number): string {
  const limpo = texto.replace(/\s+/g, " ").trim();
  if (limpo.length <= maximo) return limpo;
  const corte = limpo.slice(0, maximo - 1);
  const espaco = corte.lastIndexOf(" ");
  return `${(espaco > maximo * 0.6 ? corte.slice(0, espaco) : corte).replace(/[\s,;:.–—-]+$/, "")}…`;
}

/** Texto alternativo da imagem: as mesmas informações em frases. */
export function textoAlternativo(p: Previa): string {
  const linhas = p.linhas.map((l) => `${l.rotulo}: ${l.valor}${l.referencia ? ` (${l.referencia})` : ""}`);
  return [p.sobretitulo, p.titulo, p.texto, ...linhas].filter(Boolean).join(". ") + ".";
}

/** Descrição curta (meta description, og:description), até 160 caracteres. */
export function descricaoPrevia(p: Previa): string {
  const linhas = p.linhas.map((l) => `${l.rotulo}: ${l.valor}${l.referencia ? ` (${l.referencia})` : ""}`);
  return cortar([p.texto, ...linhas].filter(Boolean).join("; ") || p.sobretitulo, 160);
}

const legislatura = (n: number) => `${n}ª legislatura`;

export function previaDeputado(p: Perfil): Previa {
  const m = p.metricas;
  const mediana = p.comparacao.camara;
  const partidoUf = [p.mandatoAtual?.partido, p.mandatoAtual?.uf].filter(Boolean).join("-");
  const linhas: LinhaPrevia[] = [
    { rotulo: "Gasto da cota na legislatura", valor: moeda(m.gasto), referencia: `mediana da Câmara: ${moeda(mediana.gasto)}` },
  ];
  if (m.presencaVotacoes.percentual != null) {
    linhas.push({
      rotulo: "Presença em votações nominais do Plenário",
      valor: `${percentual(m.presencaVotacoes.percentual)} (${numero(m.presencaVotacoes.parte)} de ${numero(m.presencaVotacoes.total)})`,
      referencia: `mediana: ${percentual(mediana.presencaVotacoes)}`,
    });
  }
  return {
    sobretitulo: ["Câmara dos Deputados", partidoUf, legislatura(p.legislatura)].filter(Boolean).join(" · "),
    titulo: p.nome,
    linhas,
  };
}

export function previaVotacao(v: VotacaoDetalhe): Previa {
  const resultado = v.aprovada == null ? "sem resultado registrado" : v.aprovada ? "aprovada" : "rejeitada";
  const linhas: LinhaPrevia[] = [{ rotulo: v.nominal ? "Resultado registrado" : "Resultado registrado (votação simbólica)", valor: resultado }];
  // Votação simbólica não tem voto individual: o placar zerado não é um resultado, então não aparece.
  if (v.placar && v.nominal) {
    linhas.push({
      rotulo: "Placar",
      valor: `Sim ${numero(v.placar.sim)} · Não ${numero(v.placar.nao)} · outros ${numero(v.placar.outros)}`,
    });
  }
  return {
    sobretitulo: ["Votação", v.orgao?.sigla, data(v.data)].filter(Boolean).join(" · "),
    titulo: cortar(v.proposicao?.titulo ?? v.descricao, 90),
    texto: cortar(v.descricao, 200),
    linhas,
  };
}

export function previaProposicao(p: ProposicaoDetalhe): Previa {
  const linhas: LinhaPrevia[] = [];
  if (p.situacao) linhas.push({ rotulo: "Situação", valor: cortar(p.situacao, 60) });
  return {
    sobretitulo: ["Proposição", p.tipo ?? p.siglaTipo, p.apresentacao ? `apresentada em ${data(p.apresentacao)}` : null]
      .filter(Boolean)
      .join(" · "),
    titulo: p.titulo,
    texto: p.ementa ? cortar(p.ementa, 220) : undefined,
    linhas,
  };
}

export function previaPartido(d: PartidoDetalhe): Previa {
  return {
    sobretitulo: `Partido · ${legislatura(d.legislatura)}`,
    titulo: `${d.partido.sigla} — ${d.partido.nome}`,
    linhas: [
      { rotulo: "Bancada atual", valor: `${numero(d.partido.bancada)} deputados` },
      { rotulo: "Deputados que passaram pelo partido na legislatura", valor: numero(d.membros.length) },
    ],
  };
}

export function previaFrente(f: FrenteDetalhe): Previa {
  const linhas: LinhaPrevia[] = [{ rotulo: "Membros", valor: numero(f.membros.length) }];
  if (f.coordenador?.nome) linhas.push({ rotulo: "Coordenação", valor: f.coordenador.nome });
  return { sobretitulo: `Frente parlamentar · ${legislatura(f.legislatura)}`, titulo: cortar(f.titulo, 110), linhas };
}

export function previaOrgao(o: OrgaoDetalhe): Previa {
  return {
    sobretitulo: [o.tipo ?? "Órgão", String(o.ano)].join(" · "),
    titulo: cortar(`${o.sigla} — ${o.apelido ?? o.nome}`, 110),
    linhas: [
      { rotulo: "Membros", valor: numero(o.membros.length) },
      { rotulo: `Reuniões realizadas em ${o.ano}`, valor: numero(o.reunioesRealizadas) },
    ],
  };
}

/** A API devolve no máximo 100 deputados por fornecedor. */
export function previaFornecedor(f: FornecedorDetalhe): Previa {
  const deputados = f.porDeputado.length >= 100 ? "100 ou mais" : numero(f.porDeputado.length);
  return {
    sobretitulo: `Fornecedor da cota parlamentar · ${f.ano}`,
    titulo: cortar(f.nome, 110),
    linhas: [
      { rotulo: `Recebido em ${f.ano}`, valor: moeda(f.total), referencia: `${numero(f.lancamentos)} lançamentos` },
      { rotulo: "Deputados que pagaram", valor: deputados },
    ],
  };
}

/** Páginas sem imagem própria (listagens, análises, Sobre): uma imagem por seção, com uma frase fixa. */
export const SECOES: Record<string, { titulo: string; texto: string }> = {
  inicio: {
    titulo: "Dados abertos da Câmara dos Deputados",
    texto: "Despesas da cota parlamentar, votações, proposições e tramitações, com a regra de cálculo e a fonte de cada métrica.",
  },
  deputados: { titulo: "Deputados", texto: "Gastos da cota, votos, proposições e atuação de cada deputado, com a mediana da Câmara como referência." },
  gastos: { titulo: "Gastos da cota parlamentar", texto: "Despesas da cota por mês, categoria, partido e UF, com os fornecedores que mais receberam." },
  fornecedores: { titulo: "Fornecedores da cota", texto: "Quem recebeu pagamentos da cota parlamentar, por ano e categoria." },
  votacoes: { titulo: "Votações", texto: "Votações da Câmara com placar, orientações de bancada e votos individuais." },
  proposicoes: { titulo: "Proposições", texto: "Projetos e demais proposições, com autores, temas, situação e tramitação." },
  partidos: { titulo: "Partidos", texto: "Bancadas, coesão nas votações, alinhamento com o governo e gastos por partido." },
  orgaos: { titulo: "Comissões e órgãos", texto: "Comissões e demais órgãos da Câmara, com membros e reuniões." },
  agenda: { titulo: "Agenda da Câmara", texto: "Reuniões, sessões e audiências por semana." },
  frentes: {
    titulo: "Frentes parlamentares",
    texto: "Frentes da legislatura, com coordenação e membros, e a sobreposição entre elas (deputados em comum).",
  },
  analises: { titulo: "Análises", texto: "Proximidade de voto, gargalos da tramitação e valores incomuns na cota." },
  dados: {
    titulo: "Base para download",
    texto: "Conjuntos completos em CSV, um arquivo por ano, com dicionário de dados e o hash de verificação de cada arquivo.",
  },
  sobre: { titulo: "Sobre o projeto", texto: "Origem dos dados, regras de cálculo, limitações conhecidas e arquitetura do NexoPúblico." },
};

export function previaSecao(secao: string): Previa | null {
  const s = SECOES[secao];
  return s ? { sobretitulo: "NexoPúblico", titulo: s.titulo, texto: s.texto, linhas: [] } : null;
}
