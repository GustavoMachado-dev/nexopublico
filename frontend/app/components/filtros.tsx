import { useEffect, useRef, useState, type ReactNode } from "react";
import { Form, Link, useLocation, useNavigate, useSearchParams } from "react-router";
import type { Item } from "~/types/comum";
import { comParametros, type Mudancas } from "~/lib/url";
import { useLinkComParametros } from "~/lib/use-parametros";
import { useHidratado } from "~/lib/use-hidratado";
import { SeletorPeriodo, Selecao, useNativo, type Opcao } from "./controles";
import { IconeDirecao, IconeFechar, IconeFiltro } from "./icones";

export type FiltroAtivo = { param: string; valor: string; rotulo: string };
/** Filtro que vira chip quando está na URL; `texto` traduz o valor (ex.: id → nome). */
export type DefinicaoFiltro = { param: string; rotulo: string; texto?: (valor: string) => string };

/**
 * Barra de filtros padrão: um formulário GET (funciona sem JavaScript) que, com JavaScript, envia a cada
 * mudança e omite os campos vazios da URL. Parâmetros fora do formulário (ordenação, visão) são mantidos.
 * Os filtros presentes na URL aparecem como chips removíveis, com "Limpar tudo".
 */
export function BarraFiltros({
  children,
  filtros,
  manter = ["ordenarPor", "ordem", "visao"],
  vertical = false,
}: {
  children: ReactNode;
  filtros: DefinicaoFiltro[];
  manter?: string[];
  /** Campos um abaixo do outro, para a coluna de filtros (3 colunas da grade) ao lado dos resultados. */
  vertical?: boolean;
}) {
  const [busca] = useSearchParams();
  const ativos = filtrosAtivos(busca, filtros);
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const [aberto, setAberto] = useState(false);

  function enviar(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    // Com o botão que enviou (ex.: CampoOrdem), que também é um campo do formulário.
    const dados = new FormData(e.currentTarget, (e.nativeEvent as SubmitEvent).submitter);
    const novo = new URLSearchParams();
    // O botão vem antes do campo com o valor anterior (ver CampoOrdem): vale o primeiro.
    const doBotao = (e.nativeEvent as SubmitEvent).submitter?.getAttribute("name");
    for (const [chave, valor] of dados) {
      if (chave === doBotao && novo.has(chave)) continue;
      if (typeof valor === "string" && valor.trim() !== "") novo.append(chave, valor.trim());
    }
    const texto = novo.toString();
    navigate(`${pathname}${texto ? `?${texto}` : ""}`, { preventScrollReset: true });
  }

  const limpar = Object.fromEntries(ativos.map((a) => [a.param, null]));

  return (
    <div className={vertical ? "" : "mb-6"}>
      <button
        type="button"
        className="botao mb-3 md:hidden"
        aria-expanded={aberto}
        aria-controls="barra-filtros"
        onClick={() => setAberto((a) => !a)}
      >
        <IconeFiltro /> Filtros{ativos.length > 0 && ` (${ativos.length})`}
      </button>
      <Form
        id="barra-filtros"
        method="get"
        onSubmit={enviar}
        className={`${aberto ? "grid" : "hidden"} cartao grid-cols-1 gap-3 p-3 sm:p-6 md:grid ${
          vertical ? "sm:grid-cols-2 xl:grid-cols-1" : "sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-4 xl:grid-cols-6"
        }`}
      >
        {manter.flatMap((p) => busca.getAll(p).map((v) => <input key={p + v} type="hidden" name={p} value={v} />))}
        {children}
        <noscript>
          <button type="submit" className="botao-primario">
            Filtrar
          </button>
        </noscript>
      </Form>

      {ativos.length > 0 && (
        <div className="mt-3 flex flex-wrap items-center gap-2">
          <span className="suave text-xs">Filtros ativos:</span>
          {ativos.map((a) => {
            const restantes = busca.getAll(a.param).filter((v) => v !== a.valor);
            return (
              <Link
                key={a.param + a.valor}
                to={pathname + comParametros(busca, { [a.param]: restantes })}
                preventScrollReset
                className="chip hover:border-slate-400"
              >
                {a.rotulo}
                <IconeFechar className="size-3" />
                <span className="sr-only">(remover filtro)</span>
              </Link>
            );
          })}
          <Link to={pathname + comParametros(busca, limpar)} preventScrollReset className="link text-xs">
            Limpar tudo
          </Link>
        </div>
      )}
    </div>
  );
}

function Rotulo({ texto, children, className = "" }: { texto: string; children: ReactNode; className?: string }) {
  return (
    <label className={`flex flex-col gap-1 text-sm ${className}`}>
      <span className="font-medium text-slate-700 dark:text-slate-300">{texto}</span>
      {children}
    </label>
  );
}

/** Valor do campo: o informado (ex.: ano padrão vindo do loader) ou, sem ele, o da URL. */
function useValorDaUrl(nome: string, valor?: string | null) {
  const [busca] = useSearchParams();
  return valor !== undefined ? valor : busca.get(nome);
}

/**
 * Os campos não são controlados (o formulário funciona sem JavaScript). Quando o valor muda por fora
 * (chip removido, voltar no navegador), atualiza só este campo: remontar o formulário inteiro apagaria
 * o que a pessoa estivesse digitando em outro campo.
 */
function useSincronizar<E extends HTMLInputElement>(valor: string, propriedade: "value" | "checked" = "value") {
  const ref = useRef<E>(null);
  useEffect(() => {
    const campo = ref.current;
    if (!campo) return;
    if (propriedade === "checked") campo.checked = valor === "true";
    else if (campo.value !== valor) campo.value = valor;
  }, [valor, propriedade]);
  return ref;
}

const enviarAoMudar = (e: React.ChangeEvent<HTMLInputElement>) => e.currentTarget.form?.requestSubmit();

const enviarFormulario = (_: string, form: HTMLFormElement | null) => form?.requestSubmit();

/** Seleção ligada à URL, que envia o formulário ao escolher. `colunas` mostra as opções em grade (anos). */
export function CampoSelecao({
  nome,
  rotulo,
  opcoes,
  valor,
  todos = "Todos",
  colunas,
  className,
}: {
  nome: string;
  rotulo: string;
  opcoes: readonly Opcao[];
  /** Padrão: o parâmetro `nome` da URL. */
  valor?: string | null;
  todos?: string | null;
  colunas?: number;
  className?: string;
}) {
  const atual = useValorDaUrl(nome, valor) ?? "";
  return (
    <Selecao
      nome={nome}
      rotulo={rotulo}
      opcoes={opcoes}
      valor={atual}
      todos={todos}
      colunas={colunas}
      aoMudar={enviarFormulario}
      className={className}
    />
  );
}

/**
 * Período com dois parâmetros da URL (ex.: dataInicio e dataFim). Com JavaScript, no computador, um
 * calendário; sem JavaScript e no celular, dois campos de data nativos.
 */
export function CampoPeriodo({
  nomes,
  rotulo,
  rotulosNativos = ["De", "Até"],
  vazio,
}: {
  nomes: [inicio: string, fim: string];
  rotulo: string;
  rotulosNativos?: [string, string];
  /** Texto sem período escolhido (o padrão da página, ex.: "Últimos 90 dias"). */
  vazio?: string;
}) {
  const [busca] = useSearchParams();
  const nativo = useNativo();
  if (nativo) {
    return (
      <>
        <CampoTexto nome={nomes[0]} rotulo={rotulosNativos[0]} tipo="date" />
        <CampoTexto nome={nomes[1]} rotulo={rotulosNativos[1]} tipo="date" />
      </>
    );
  }
  return (
    <SeletorPeriodo
      rotulo={rotulo}
      nomes={nomes}
      valor={[busca.get(nomes[0]) ?? "", busca.get(nomes[1]) ?? ""]}
      vazio={vazio}
      aoMudar={(_, __, form) => form?.requestSubmit()}
    />
  );
}

/** Um filtro só, solto no topo da página: formulário GET que vai para a nova URL ao escolher. */
export function FiltroRapido({
  nome,
  rotulo,
  opcoes,
  valor,
  action,
  rotuloVisivel = true,
  colunas,
}: {
  nome: string;
  rotulo: string;
  opcoes: readonly Opcao[];
  valor: string;
  action?: string;
  rotuloVisivel?: boolean;
  colunas?: number;
}) {
  return (
    <Form method="get" action={action} className="flex items-center gap-2">
      <Selecao
        nome={nome}
        rotulo={rotulo}
        opcoes={opcoes}
        valor={valor}
        todos={null}
        colunas={colunas}
        disposicao="linha"
        rotuloVisivel={rotuloVisivel}
        aoMudar={enviarFormulario}
      />
      <noscript>
        <button className="botao">Ver</button>
      </noscript>
    </Form>
  );
}

export function CampoTexto({
  nome,
  rotulo,
  valor,
  placeholder,
  tipo = "search",
  className,
  maxLength = 80,
}: {
  nome: string;
  rotulo: string;
  /** Padrão: o parâmetro `nome` da URL. */
  valor?: string | null;
  placeholder?: string;
  tipo?: "search" | "number" | "date";
  className?: string;
  maxLength?: number;
}) {
  const atual = useValorDaUrl(nome, valor) ?? "";
  const ref = useSincronizar<HTMLInputElement>(atual);
  return (
    <Rotulo texto={rotulo} className={className}>
      <input
        ref={ref}
        type={tipo}
        name={nome}
        defaultValue={atual}
        placeholder={placeholder}
        maxLength={tipo === "search" ? maxLength : undefined}
        min={tipo === "number" ? 1 : undefined}
        // Texto envia no Enter ou ao sair do campo; datas e números, ao mudar.
        onChange={tipo === "date" ? enviarAoMudar : undefined}
        onBlur={(e) => {
          if (tipo !== "date" && e.currentTarget.value !== atual) e.currentTarget.form?.requestSubmit();
        }}
        className="campo"
      />
    </Rotulo>
  );
}

/** Interruptor. Ligado, envia `nome=valor`; desligado, o parâmetro sai da URL. */
export function CampoMarcar({ nome, rotulo, valor = "true" }: { nome: string; rotulo: string; valor?: string }) {
  const atual = useValorDaUrl(nome) ?? "";
  const ref = useSincronizar<HTMLInputElement>(String(atual === valor), "checked");
  return (
    <label className="flex min-h-[38px] cursor-pointer items-center gap-2.5 self-end text-sm font-medium text-slate-700 dark:text-slate-300">
      <input
        ref={ref}
        type="checkbox"
        role="switch"
        name={nome}
        value={valor}
        defaultChecked={atual === valor}
        onChange={enviarAoMudar}
        className="chave"
      />
      {rotulo}
    </label>
  );
}

/**
 * Alternância de visão fora do formulário de filtros (ex.: Cartões/Tabela, número de grupos): links que mudam
 * parâmetros da URL, então funcionam sem JavaScript e ficam no link compartilhado.
 */
export function Alternancia({
  rotulo,
  opcoes,
}: {
  rotulo: string;
  opcoes: readonly { chave: string; texto: ReactNode; mudancas: Mudancas; ativa: boolean; titulo?: string }[];
}) {
  const linkCom = useLinkComParametros();
  return (
    <div className="trilho-segmentos" role="group" aria-label={rotulo}>
      {opcoes.map((o) => (
        <Link
          key={o.chave}
          to={linkCom(o.mudancas)}
          preventScrollReset
          aria-current={o.ativa ? "true" : undefined}
          title={o.titulo}
          className="segmento"
        >
          {o.texto}
        </Link>
      ))}
    </div>
  );
}

/** Poucas opções (2 a 4) visíveis lado a lado; radios nativos. `todos` é a opção sem filtro. */
export function CampoSegmentado({
  nome,
  rotulo,
  opcoes,
  valor,
  todos = "Todos",
  className = "",
}: {
  nome: string;
  rotulo: string;
  opcoes: readonly { valor: string; texto: string }[];
  /** Padrão: o parâmetro `nome` da URL (ex.: o valor padrão quando ele não está na URL). */
  valor?: string | null;
  todos?: string | null;
  className?: string;
}) {
  const atual = useValorDaUrl(nome, valor) ?? "";
  const ref = useRef<HTMLFieldSetElement>(null);
  // Como em useSincronizar: acompanha a URL sem remontar o formulário.
  useEffect(() => {
    const marcado = ref.current?.querySelector<HTMLInputElement>(`input[value="${CSS.escape(atual)}"]`);
    if (marcado) marcado.checked = true;
  }, [atual]);
  const todas = todos != null ? [{ valor: "", texto: todos }, ...opcoes] : opcoes;
  // Com três ou mais opções, o campo ocupa duas colunas da barra e o trilho as preenche (opções de largura igual), na
  // altura dos outros campos (38 px); nunca encolhe abaixo do texto das opções.
  return (
    <fieldset ref={ref} className={`flex min-w-0 flex-col gap-1 text-sm ${todas.length >= 3 ? "md:col-span-2" : ""} ${className}`}>
      <legend className="mb-1 font-medium text-slate-700 dark:text-slate-300">{rotulo}</legend>
      <div className="trilho-segmentos min-h-[38px] w-full min-w-max">
        {todas.map((o) => (
          <label key={o.valor} className="segmento">
            <input
              type="radio"
              name={nome}
              value={o.valor}
              defaultChecked={o.valor === atual}
              onChange={enviarAoMudar}
              className="sr-only"
            />
            {o.texto}
          </label>
        ))}
      </div>
    </fieldset>
  );
}

/**
 * Inverte a ordem da lista. É um botão de envio com `name`/`value`, então também funciona sem
 * JavaScript; `atual` é a ordem em vigor (a da URL ou o padrão da ordenação).
 *
 * Com JavaScript, um campo oculto guarda a ordem da URL para ela sobreviver à troca de outro filtro.
 * Sem JavaScript ele não existe: o envio nativo mandaria `ordem` duas vezes.
 */
export function CampoOrdem({
  nome = "ordem",
  atual,
  alfabetica,
}: {
  nome?: string;
  atual: "asc" | "desc";
  /** Ordenação por texto: mostra A–Z / Z–A em vez de Menor / Maior primeiro. */
  alfabetica: boolean;
}) {
  const daUrl = useValorDaUrl(nome);
  const hidratado = useHidratado();
  const texto = alfabetica ? (atual === "asc" ? "A–Z" : "Z–A") : atual === "asc" ? "Menor primeiro" : "Maior primeiro";
  return (
    <div className="flex flex-col gap-1 self-end text-sm">
      <span className="font-medium text-slate-700 dark:text-slate-300">Ordem</span>
      <button
        type="submit"
        name={nome}
        value={atual === "asc" ? "desc" : "asc"}
        className="botao min-h-[38px] justify-start"
        title="Inverter a ordem"
      >
        <IconeDirecao direcao={atual} />
        {texto}
        <span className="sr-only">(inverter a ordem)</span>
      </button>
      {hidratado && daUrl && <input type="hidden" name={nome} value={daUrl} />}
    </div>
  );
}

// ---------------------------------------------------------------- opções comuns

/** Itens com sigla mostram a sigla e, na lista, o nome ao lado (ex.: órgão "CCJC" — Constituição e Justiça). */
export const opcoesItens = (itens: readonly Item[], usarSigla = false): Opcao[] =>
  itens.map((i) =>
    usarSigla || !i.sigla
      ? { valor: usarSigla && i.sigla ? i.sigla : i.id, texto: i.nome }
      : { valor: i.id, texto: i.sigla, detalhe: i.nome },
  );

/** O valor é a sigla (ex.: partido "PT"); a lista mostra o nome ao lado. */
export const opcoesSiglas = (itens: readonly Item[]): Opcao[] =>
  itens.map((i) => ({ valor: i.sigla ?? i.id, texto: i.sigla ?? i.nome, detalhe: i.sigla ? i.nome : undefined }));

/** Anos com dados; o corrente vem marcado como parcial (a Câmara ainda publica lançamentos). */
export const opcoesAnos = (anos: readonly number[]): Opcao[] => {
  const corrente = new Date().getFullYear();
  return anos.map((a) => ({ valor: String(a), texto: String(a), detalhe: a === corrente ? "parcial" : undefined }));
};

/** Rótulo do chip a partir das opções (ex.: id da categoria → nome). */
export function rotuloDe(opcoes: readonly Opcao[], valor: string) {
  return opcoes.find((o) => o.valor === valor)?.texto ?? valor;
}

/** Monta a lista de chips a partir dos parâmetros presentes na URL. */
function filtrosAtivos(busca: URLSearchParams, definicoes: DefinicaoFiltro[]): FiltroAtivo[] {
  return definicoes.flatMap((d) =>
    busca
      .getAll(d.param)
      .filter((v) => v.trim() !== "")
      .map((v) => ({ param: d.param, valor: v, rotulo: `${d.rotulo}: ${d.texto ? d.texto(v) : v}` })),
  );
}
