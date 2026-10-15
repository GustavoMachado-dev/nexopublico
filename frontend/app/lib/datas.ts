/**
 * Datas de calendário ("YYYY-MM-DD") sem fuso: as contas são feitas em UTC para o dia não mudar com o
 * fuso do servidor ou do navegador.
 */

const DIA_MS = 86_400_000;

/** Hoje no horário de Brasília, como "YYYY-MM-DD". */
export function hojeEmBrasilia(agora = new Date()): string {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "America/Sao_Paulo" }).format(agora);
}

export function somarDias(dia: string, dias: number): string {
  return new Date(Date.parse(`${dia}T00:00:00Z`) + dias * DIA_MS).toISOString().slice(0, 10);
}

/** Segunda-feira da semana do dia. */
export function inicioDaSemana(dia: string): string {
  const semana = new Date(`${dia}T00:00:00Z`).getUTCDay(); // 0 = domingo
  return somarDias(dia, semana === 0 ? -6 : 1 - semana);
}

export function valida(dia: string | null | undefined): dia is string {
  return !!dia && /^\d{4}-\d{2}-\d{2}$/.test(dia) && !Number.isNaN(Date.parse(`${dia}T00:00:00Z`));
}

const SEMANA = ["domingo", "segunda-feira", "terça-feira", "quarta-feira", "quinta-feira", "sexta-feira", "sábado"];

/** "2026-10-13" → "terça-feira". */
export function diaDaSemana(dia: string): string {
  return SEMANA[new Date(`${dia}T00:00:00Z`).getUTCDay()];
}
