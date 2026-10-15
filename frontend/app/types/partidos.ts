/** Tipos do domínio partidos: listagem e detalhe, com bancada e migrações. */
import type { DeputadoRef, Indicador } from "./comum";

export type Partido = {
  id: number;
  sigla: string;
  nome: string;
  bancada: number;
  coesaoMedia: number | null;
  alinhamentoGoverno: Indicador;
  gastoTotal: number | null;
  gastoMedioPorDeputado: number | null;
};

export type Migracao = { deputado: DeputadoRef; outroPartido: string | null; data: string | null };

export type PartidoDetalhe = {
  partido: Partido;
  numeroEleitoral: number | null;
  urlLogo: string | null;
  legislatura: number;
  membros: { deputado: DeputadoRef; situacao: string | null }[];
  entradas: Migracao[];
  saidas: Migracao[];
  bancadaNoTempo: { mes: string; deputados: number }[];
};
