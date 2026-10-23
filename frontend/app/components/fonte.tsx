import { Link } from "react-router";
import { IconeAlerta, IconeOk, IconeRelogio } from "./icones";
import { instante, numero, plural } from "~/lib/formato";
import { nomeRecurso } from "~/lib/recursos";
import type { EstadoAlvo, Pendencia, SituacaoFonte } from "~/types/referencias";

/*
 * Situação da fonte (Câmara): o site sempre responde da base própria; estes componentes dizem se a Câmara está
 * respondendo, até quando vão os dados exibidos e se alguma carga foi recusada. O estado vem sempre com ícone e
 * texto, nunca só com cor.
 */

const ESTADOS: Record<EstadoAlvo["estado"], { texto: string; tom: string; Icone: typeof IconeOk }> = {
  ONLINE: { texto: "No ar", tom: "text-emerald-700 dark:text-emerald-400", Icone: IconeOk },
  LENTA: { texto: "Lenta", tom: "text-amber-700 dark:text-amber-400", Icone: IconeRelogio },
  INSTAVEL: { texto: "Instável", tom: "text-amber-700 dark:text-amber-400", Icone: IconeAlerta },
  FORA: { texto: "Fora do ar", tom: "text-red-700 dark:text-red-400", Icone: IconeAlerta },
  SEM_DADOS: { texto: "Sem verificação recente", tom: "text-slate-600 dark:text-slate-400", Icone: IconeRelogio },
};

/** Há algo que quem lê os dados precisa saber agora. */
export function temProblema(f: SituacaoFonte) {
  return f.arquivos.estado === "FORA" || f.api.estado === "FORA" || f.recusas.length > 0;
}

function Estado({ estado, className = "" }: { estado: EstadoAlvo["estado"]; className?: string }) {
  const { texto, tom, Icone } = ESTADOS[estado];
  return (
    <span className={`inline-flex items-center gap-1 font-medium ${tom} ${className}`}>
      <Icone className="size-3.5" aria-hidden="true" />
      {texto}
    </span>
  );
}

/** O rodapé só mostra a Câmara quando há algo a saber: lentidão, instabilidade, queda ou carga recusada. */
export function fonteMerecaAviso(f: SituacaoFonte) {
  const estado = pior(f.api.estado, f.arquivos.estado);
  return (estado !== "ONLINE" && estado !== "SEM_DADOS") || f.recusas.length > 0;
}

/** Uma linha no rodapé, quando fonteMerecaAviso. */
export function IndicadorFonte({ fonte }: { fonte: SituacaoFonte }) {
  return (
    <Link to="/sobre#fonte" className="inline-flex flex-wrap items-center gap-x-1.5 hover:underline">
      Câmara: <Estado estado={pior(fonte.api.estado, fonte.arquivos.estado)} />
      {fonte.arquivos.publicadoEm && <span>· arquivos publicados em {instante(fonte.arquivos.publicadoEm)}</span>}
    </Link>
  );
}

/** Aviso no topo das páginas, só quando a Câmara está fora do ar ou alguma carga foi recusada. */
export function AvisoFonte({ fonte }: { fonte: SituacaoFonte }) {
  if (!temProblema(fonte)) return null;
  const fora = fonte.arquivos.estado === "FORA" ? fonte.arquivos : fonte.api.estado === "FORA" ? fonte.api : null;
  return (
    <div role="status" className="flex gap-3 rounded-xl border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-950 dark:border-amber-800 dark:bg-amber-950/40 dark:text-amber-100">
      <IconeAlerta className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
      <div className="space-y-1">
        {fora && (
          <p>
            <span className="font-semibold">A Câmara não responde{fora.desde ? ` desde ${instante(fora.desde)}` : ""}.</span> O site
            continua funcionando com a base própria, com dados atualizados até {instante(fonte.dadosAtualizadosEm)}.
          </p>
        )}
        {fonte.recusas.length > 0 && (
          <p>
            <span className="font-semibold">
              {fonte.recusas.length === 1
                ? `O arquivo de ${nomeRecurso(fonte.recusas[0].recurso).toLowerCase()}${fonte.recusas[0].ano ? ` de ${fonte.recusas[0].ano}` : ""} chegou num formato inesperado.`
                : `${plural(fonte.recusas.length, "arquivo", "arquivos")} da Câmara chegaram num formato inesperado.`}
            </span>{" "}
            A atualização foi recusada para não gravar dados errados; o site mostra os dados da última carga válida
            {fonte.recusas.length === 1 && fonte.recusas[0].ultimaBoaEm ? `, de ${instante(fonte.recusas[0].ultimaBoaEm)}` : ""}.
          </p>
        )}
        <Link to="/sobre#fonte" className="font-medium underline underline-offset-2">
          Detalhes
        </Link>
      </div>
    </div>
  );
}

/** Painel completo, na página Sobre. */
export function CartaoFonte({ fonte }: { fonte: SituacaoFonte }) {
  return (
    <div className="space-y-5">
      <p className="text-sm leading-relaxed">
        As páginas são respondidas a partir da base própria do projeto, atualizada periodicamente com os dados da Câmara. Em caso de
        indisponibilidade da fonte, o site mantém os últimos dados válidos.
      </p>
      <div className="grid gap-3 md:grid-cols-2">
        <Alvo titulo="Portal de arquivos em massa" descricao="Origem de quase todos os dados do site." alvo={fonte.arquivos} />
        <Alvo titulo="API de Dados Abertos" descricao="Usada para proposições pedidas que ainda não estão na base." alvo={fonte.api} />
      </div>
      <p className="text-sm">
        Dados exibidos atualizados até <span className="font-semibold tabular-nums">{instante(fonte.dadosAtualizadosEm)}</span> (última
        carga concluída).
      </p>
      {fonte.recusas.length > 0 && (
        <ListaPendencias
          titulo="Atualizações recusadas"
          descricao="O arquivo não passou na validação e nada dele foi gravado. Os dados desses conjuntos param na última carga válida."
          itens={fonte.recusas}
        />
      )}
      {fonte.avisos.length > 0 && (
        <ListaPendencias
          titulo="Mudanças de formato sem impacto"
          descricao="O cabeçalho do arquivo mudou, mas as colunas usadas continuam lá; a carga foi concluída."
          itens={fonte.avisos}
        />
      )}
      {fonte.recusas.length === 0 && fonte.avisos.length === 0 && (
        <p className="suave text-sm">Nenhuma atualização recusada e nenhuma mudança de formato nas últimas cargas.</p>
      )}
    </div>
  );
}

function Alvo({ titulo, descricao, alvo }: { titulo: string; descricao: string; alvo: EstadoAlvo }) {
  return (
    <div className="rounded-lg border border-slate-200 p-4 dark:border-slate-800">
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <h3 className="text-sm font-semibold">{titulo}</h3>
        <Estado estado={alvo.estado} className="text-sm" />
      </div>
      <p className="suave text-xs">{descricao}</p>
      <dl className="mt-3 grid grid-cols-[auto_1fr] gap-x-3 gap-y-1 text-sm">
        {alvo.desde && (
          <>
            <dt className="suave">Nesta situação desde</dt>
            <dd className="tabular-nums">{instante(alvo.desde)}</dd>
          </>
        )}
        <dt className="suave">Última verificação</dt>
        <dd className="tabular-nums">
          {instante(alvo.verificadoEm)}
          {alvo.latenciaMs != null && <span className="suave"> · {numero(alvo.latenciaMs)} ms</span>}
        </dd>
        {alvo.estado !== "ONLINE" && (
          <>
            <dt className="suave">Última resposta válida</dt>
            <dd className="tabular-nums">{instante(alvo.respondeuEm)}</dd>
          </>
        )}
        {alvo.detalhe && (
          <>
            <dt className="suave">Problema</dt>
            <dd>{alvo.detalhe}</dd>
          </>
        )}
        {alvo.publicadoEm && (
          <>
            <dt className="suave">Publicação pela Câmara</dt>
            <dd className="tabular-nums">{instante(alvo.publicadoEm)}</dd>
          </>
        )}
      </dl>
    </div>
  );
}

function ListaPendencias({ titulo, descricao, itens }: { titulo: string; descricao: string; itens: readonly Pendencia[] }) {
  return (
    <div>
      <h3 className="text-sm font-semibold">{titulo}</h3>
      <p className="suave mb-2 text-xs">{descricao}</p>
      <ul className="divide-y divide-slate-100 text-sm dark:divide-slate-800">
        {itens.map((p) => (
          <li key={`${p.recurso}-${p.ano}-${p.quando}`} className="py-2">
            <div className="font-medium">
              {nomeRecurso(p.recurso)}
              {p.ano && ` ${p.ano}`}
              {p.motivo && <span className="suave font-normal"> · {p.motivo === "FORMATO" ? "formato" : "volume ou conteúdo"}</span>}
            </div>
            <div className="suave text-xs tabular-nums">
              em {instante(p.quando)}
              {p.motivo && ` · dados válidos até ${instante(p.ultimaBoaEm)}`}
            </div>
            {p.mensagem && <p className="mt-1 text-xs break-words">{p.mensagem}</p>}
          </li>
        ))}
      </ul>
    </div>
  );
}

/** O estado mais grave dos dois, para o resumo de uma linha. */
function pior(a: EstadoAlvo["estado"], b: EstadoAlvo["estado"]) {
  const ordem: EstadoAlvo["estado"][] = ["ONLINE", "SEM_DADOS", "LENTA", "INSTAVEL", "FORA"];
  return ordem.indexOf(a) >= ordem.indexOf(b) ? a : b;
}
