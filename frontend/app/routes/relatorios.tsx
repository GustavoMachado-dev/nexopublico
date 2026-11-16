import { useEffect, useMemo, useRef, useState } from "react";
import { Link, useFetcher, useRouteLoaderData } from "react-router";
import type { Route } from "./+types/relatorios";
import type { loader as rootLoader } from "~/root";
import { AccountMessage } from "~/components/conta";
import { PageMeta } from "~/components/compartilhamento";
import { IconDownload, IconCopy, IconExternal, IconClose } from "~/components/icones";
import { ReportText } from "~/components/relatorio";
import { DeputyPicker } from "~/components/seletor-deputado";
import { Selection } from "~/components/controles";
import { Section, PageTitle } from "~/components/ui";
import { field, callAccount, requireSameOrigin, readForm, problemMessage, sessionToken, requestUser } from "~/lib/conta.server";
import { config } from "~/lib/config.server";
import { appendix, header, doc, buildData, aiPackage, approximateTokens, type DataSlice } from "~/lib/relatorio/contexto";
import { cost, maxCost, dollars, EFFORTS, model as dadosModelo, DEFAULT_MODEL, MODELS, PRICE_REVIEW, DEFAULT_OUTPUT, OUTPUTS, INPUT_CAP, type Effort } from "~/lib/relatorio/modelos";
import { countTokens, generate, listModels, type Result } from "~/lib/relatorio/provedor";
import { toProvider, fromProvider, registeredModel, atProvider, provider as dadosProvedor, DEFAULT_PROVIDER, PROVIDERS, type ProviderId } from "~/lib/relatorio/provedores";
import { readKey, buildKey, SLICE_KINDS, type SliceKind } from "~/lib/relatorio/recortes";
import { REPORT_SYSTEM, SYSTEM_VERSION } from "~/lib/relatorio/sistema";
import { useReferences } from "~/lib/use-referencias";
import { availableYears } from "~/server/referencias.server";

/*
 * AI reports using the user's own API key, with the provider of their choice (docs/spec-contas-ia-infra.md, C4 and
 * 6.9). Requires JavaScript: the model call goes out from the browser, straight to the provider, and the key never
 * passes through NexoPúblico. Only this page has the providers in the CSP connect-src (Caddyfile); that is why links
 * here reload the document (reloadDocument), so the page arrives with its own CSP.
 *
 * The action only saves the finished report to the account (without the key and without the data sent, only its
 * origin).
 */

export async function loader({ request }: Route.LoaderArgs) {
  const url = new URL(request.url);
  const initials = url.searchParams.getAll("recorte").filter((c) => readKey(c) != null).slice(0, 10);
  const [years, user] = await Promise.all([availableYears("despesas"), requestUser(request)]);
  return { iniciais: initials, anos: years, logado: user != null, contas: config.contas, site: config.siteUrl ?? url.origin };
}

export async function action({ request }: Route.ActionArgs) {
  requireSameOrigin(request);
  const token = sessionToken(request);
  if (!token || !(await requestUser(request))) return { erro: "Entre na sua conta para salvar relatórios." };
  const f = await readForm(request);
  let report: Record<string, unknown>;
  try {
    report = JSON.parse(field(f, "relatorio")) as Record<string, unknown>;
  } catch {
    return { erro: "Relatório inválido." };
  }
  const r = await callAccount<{ id: number }>("/relatorios/salvar", { ...report, sessao: token });
  return r.ok ? { salvo: r.dados.id } : { erro: problemMessage(r.problema) };
}

/** One key and one model stored per provider; the last chosen provider is stored too. */
const storedKey = (id: ProviderId) => `nexo:chave-${id}`;
const storedModel = (id: ProviderId) => `nexo:modelo-${id}`;
const STORED_PROVIDER = "nexo:provedor";

function readLocal(name: string): string | null {
  try {
    return localStorage.getItem(name);
  } catch {
    return null;
  }
}

function writeLocal(name: string, value: string) {
  try {
    if (value) localStorage.setItem(name, value);
    else localStorage.removeItem(name);
  } catch {
    // Storage blocked: applies to this page only.
  }
}

/*
 * Request suggestions, in groups, as a starting point for interpreting the data. All of them ask for description and
 * context, never assessment (the system prompt already forbids judging people, parties or conduct); each one fits one
 * or more slice types. Clicking one replaces the request text.
 */
const READY_REQUESTS: readonly { grupo: string; itens: readonly string[] }[] = [
  {
    grupo: "Resumo e interpretação",
    itens: [
      "Resuma os dados em linguagem acessível, com os números principais e o que eles significam.",
      "Explique estes dados para quem não acompanha a Câmara, definindo cada métrica citada.",
      "Aponte os padrões e os pontos fora do comum nos dados, explicando a que se referem, sem avaliá-los.",
      "Liste três perguntas que estes dados permitem responder e responda cada uma com os números.",
      "Aponte o que estes dados não permitem afirmar, para evitar conclusões indevidas.",
    ],
  },
  {
    grupo: "Gastos da cota",
    itens: [
      "Liste as categorias de gasto em ordem decrescente de valor, com a participação de cada uma no total.",
      "Monte uma tabela das categorias com valor total, número de lançamentos e valor médio por lançamento.",
      "Descreva a distribuição dos gastos entre as categorias e os principais fornecedores, quando houver.",
    ],
  },
  {
    grupo: "Comparação de deputados",
    itens: [
      "Compare os deputados nas métricas e nos gastos por categoria e aponte as maiores diferenças, sem avaliá-las.",
      "Destaque em que cada deputado mais se distancia dos demais, dizendo a métrica e a diferença.",
      "Contextualize cada valor comparando-o com a mediana dos deputados do conjunto.",
    ],
  },
  {
    grupo: "Votações e proposições",
    itens: [
      "Descreva a votação: resultado, placar, orientações e como cada partido votou.",
      "Aponte os partidos cujos votos divergiram da orientação da própria liderança.",
      "Descreva a tramitação da proposição em ordem cronológica e a situação atual.",
      "Explique, em linguagem simples, o que a proposição propõe e em que etapa está.",
    ],
  },
];

/*
 * Two usage modes. "levar": the bundle (instructions, data and request) is assembled here and copied or downloaded, to
 * paste into the AI chat the person already uses — no API key. "gerar": the model call goes out from the browser with
 * the user's own key (the original flow). The mode is remembered for the next visit.
 */
type Mode = "levar" | "gerar";
const STORED_MODE = "nexo:relatorio-modo";

/** Chat interfaces where the bundle can be pasted. Opening one is a plain navigation; no data leaves this page. */
const AI_CHATS: readonly { nome: string; url: string }[] = [
  { nome: "ChatGPT", url: "https://chatgpt.com/" },
  { nome: "Claude", url: "https://claude.ai/new" },
  { nome: "Gemini", url: "https://gemini.google.com/app" },
  { nome: "Le Chat", url: "https://chat.mistral.ai/chat" },
  { nome: "Grok", url: "https://grok.com/" },
  { nome: "DeepSeek", url: "https://chat.deepseek.com/" },
];

type Generation =
  | { estado: "ocioso" }
  | { estado: "gerando"; texto: string; inicio: string }
  | { estado: "pronto"; resultado: Result; inicio: string }
  | { estado: "erro"; mensagem: string; texto?: string };

function readStoredKey(id: ProviderId): { chave: string; lembrar: boolean } {
  try {
    const local = localStorage.getItem(storedKey(id));
    if (local) return { chave: local, lembrar: true };
    return { chave: sessionStorage.getItem(storedKey(id)) ?? "", lembrar: false };
  } catch {
    return { chave: "", lembrar: false };
  }
}

function storeKey(id: ProviderId, key: string, remember: boolean) {
  try {
    localStorage.removeItem(storedKey(id));
    sessionStorage.removeItem(storedKey(id));
    if (key) (remember ? localStorage : sessionStorage).setItem(storedKey(id), key);
  } catch {
    // Storage blocked: the key stays only in this page's memory.
  }
}

export default function Reports({ loaderData }: Route.ComponentProps) {
  const { iniciais: initials, anos: years, logado: loggedIn, contas: accounts, site } = loaderData;
  const [hydrated, setHydrated] = useState(false);
  const [mode, setMode] = useState<Mode>("levar");
  const [providerId, setProviderId] = useState<ProviderId>(DEFAULT_PROVIDER);
  const [freeModel, setFreeModel] = useState("");
  const [modelList, setModelList] = useState<{ provedor: ProviderId; modelos: string[] } | null>(null);
  const [listing, setListing] = useState(false);
  const [listError, setListError] = useState<string | null>(null);
  const [key, setKey] = useState("");
  const [remember, setRemember] = useState(false);
  const [showKey, setShowKey] = useState(false);
  const [slices, setSlices] = useState<DataSlice[]>([]);
  const [loading, setLoading] = useState<string[]>([]);
  const [sliceError, setSliceError] = useState<string | null>(null);
  const [input, setRequest] = useState("");
  const [modelId, setModelId] = useState(DEFAULT_MODEL);
  const [effort, setEffort] = useState<Effort>("medium");
  const [maxTokens, setMaxTokens] = useState<number>(DEFAULT_OUTPUT);
  const [count, setCount] = useState<{ tokens: number; base: string } | null>(null);
  const [counting, setCounting] = useState(false);
  const [generation, setGeneration] = useState<Generation>({ estado: "ocioso" });
  const cancel = useRef<AbortController | null>(null);

  useEffect(() => {
    const saved = readLocal(STORED_PROVIDER);
    const id = PROVIDERS.some((p) => p.id === saved) ? (saved as ProviderId) : DEFAULT_PROVIDER;
    switchProvider(id);
    if (readLocal(STORED_MODE) === "gerar") setMode("gerar");
    setHydrated(true);
    initials.forEach((c) => add(c));
    // Only when the page opens.
  }, []);

  /** Switches mode: remembered for the next visit (empty for the default, so as not to clutter storage). */
  function switchMode(m: Mode) {
    setMode(m);
    writeLocal(STORED_MODE, m === "levar" ? "" : m);
  }

  useEffect(() => {
    if (hydrated) storeKey(providerId, key.trim(), remember);
  }, [key, remember, hydrated]);

  useEffect(() => {
    if (hydrated && providerId !== "anthropic") writeLocal(storedModel(providerId), freeModel.trim());
  }, [freeModel, hydrated]);

  /** Switches provider: each one has its own stored key and model. */
  function switchProvider(id: ProviderId) {
    const g = readStoredKey(id);
    setProviderId(id);
    setKey(g.chave);
    setRemember(g.lembrar);
    setShowKey(false);
    setFreeModel(readLocal(storedModel(id)) ?? "");
    setListError(null);
    setCount(null);
    writeLocal(STORED_PROVIDER, id === DEFAULT_PROVIDER ? "" : id);
  }

  async function loadModels() {
    setListing(true);
    setListError(null);
    try {
      const models = await listModels(providerId, key.trim());
      setModelList({ provedor: providerId, modelos: models });
      if (models.length === 0) setListError("O provedor não informou a lista. Digite o nome do modelo.");
    } catch (e) {
      setListError((e as Error).message);
    } finally {
      setListing(false);
    }
  }

  async function add(sliceKey: string) {
    setSliceError(null);
    if (slices.some((r) => r.chave === sliceKey) || loading.includes(sliceKey)) return;
    setLoading((c) => [...c, sliceKey]);
    try {
      const reply = await fetch(`/relatorios/dados?chave=${encodeURIComponent(sliceKey)}`);
      const body = (await reply.json()) as DataSlice | { erro: string };
      if ("erro" in body) setSliceError(body.erro);
      else setSlices((rs) => (rs.some((r) => r.chave === body.chave) ? rs : [...rs, body]));
    } catch {
      setSliceError("Não foi possível obter os dados agora. Tente de novo.");
    } finally {
      setLoading((c) => c.filter((x) => x !== sliceKey));
    }
  }

  const data = useMemo(() => buildData(slices), [slices]);
  const dataPackage = useMemo(() => aiPackage(REPORT_SYSTEM, slices, input), [slices, input]);
  const m = dadosModelo(modelId);
  const pv = dadosProvedor(providerId);
  const claude = providerId === "anthropic";
  const chosenModel = claude ? modelId : freeModel.trim();
  const providerRequest = { provedor: providerId, chave: key.trim(), modelo: chosenModel, esforco: effort, maxTokens, dados: data, pedido: input.trim() };
  const countBase = `${providerId}|${chosenModel}|${data}|${input.trim()}`;
  const currentCount = count?.base === countBase ? count.tokens : null;
  const approximate = approximateTokens(data + input);
  const aboveCap = (currentCount ?? approximate) > INPUT_CAP;
  const generating = generation.estado === "gerando";
  const canSubmit = hydrated && !!key.trim() && !!chosenModel && slices.length > 0 && !!input.trim() && !generating && !aboveCap;

  async function estimate() {
    setCounting(true);
    try {
      const tokens = await countTokens(providerRequest);
      if (tokens != null) setCount({ tokens, base: countBase });
    } catch (e) {
      setGeneration({ estado: "erro", mensagem: (e as Error).message });
    } finally {
      setCounting(false);
    }
  }

  async function send() {
    const start = new Date().toISOString();
    const control = new AbortController();
    cancel.current = control;
    setGeneration({ estado: "gerando", texto: "", inicio: start });
    try {
      const counted = currentCount ?? (await countTokens(providerRequest));
      if (counted != null) setCount({ tokens: counted, base: countBase });
      const tokens = counted ?? approximate;
      if (tokens > INPUT_CAP) {
        setGeneration({ estado: "erro", mensagem: "Os dados escolhidos são grandes demais para um relatório. Remova algum recorte." });
        return;
      }
      const result = await generate(providerRequest, (text) => setGeneration({ estado: "gerando", texto: text, inicio: start }), control.signal);
      setGeneration({ estado: "pronto", resultado: result, inicio: start });
    } catch (e) {
      setGeneration((g) => ({ estado: "erro", mensagem: (e as Error).message, texto: g.estado === "gerando" ? g.texto : undefined }));
    } finally {
      cancel.current = null;
    }
  }

  return (
    <>
      <PageMeta titulo="Relatórios com IA" descricao="Reúna dados abertos da Câmara organizados pelo NexoPúblico e um pedido, e leve o conjunto para a IA da sua preferência: copie para colar em qualquer chat ou gere aqui com a sua chave de API." />
      <PageTitle
        titulo="Relatórios com IA"
        descricao="Escolha os dados, descreva o relatório e leve o conjunto para a IA da sua preferência. Copie o texto pronto para colar em qualquer chat (ChatGPT, Claude, Gemini e outros), sem chave, ou gere o relatório aqui mesmo com a sua chave de API."
        actions={
          loggedIn ? (
            <Link to="/conta/relatorios" className="botao">
              Relatórios salvos
            </Link>
          ) : undefined
        }
      />
      <noscript>
        <AccountMessage tone="erro">Esta página precisa de JavaScript: o conjunto é montado e o texto é gerado no seu navegador.</AccountMessage>
      </noscript>

      <ModePicker mode={mode} onValueChange={switchMode} />

      <div className="mt-6 grid gap-6 xl:grid-cols-[minmax(0,3fr)_minmax(0,1fr)]">
        <div className="flex min-w-0 flex-col gap-5">
          <Section titulo="1. Dados">
            <SliceChoice years={years} onAdd={add} />
            {sliceError && (
              <div className="mt-3">
                <AccountMessage tone="erro">{sliceError}</AccountMessage>
              </div>
            )}
            {(slices.length > 0 || loading.length > 0) && (
              <ul className="mt-4 divide-y divide-slate-200 rounded-lg border border-slate-200 dark:divide-slate-700 dark:border-slate-700">
                {slices.map((r) => (
                  <li key={r.chave} className="flex items-start justify-between gap-3 px-3 py-2.5 text-sm">
                    <div className="min-w-0">
                      <div className="font-medium">{r.rotulo}</div>
                      <div className="suave truncate text-xs">
                        {r.fonte}
                        {r.carga && ` · carga de ${r.carga.split("-").reverse().join("/")}`}
                      </div>
                      <details className="mt-1">
                        <summary className="suave cursor-pointer text-xs">Ver o que será enviado</summary>
                        <pre className="mt-1 max-h-60 overflow-auto rounded bg-slate-100 p-2 text-[11px] dark:bg-slate-800">{JSON.stringify(r.dados, null, 1)}</pre>
                      </details>
                    </div>
                    <button type="button" onClick={() => setSlices((rs) => rs.filter((x) => x.chave !== r.chave))} className="suave shrink-0 p-1 hover:text-red-700" aria-label={`Remover ${r.rotulo}`}>
                      <IconClose />
                    </button>
                  </li>
                ))}
                {loading.map((c) => (
                  <li key={c} className="suave px-3 py-2.5 text-sm">
                    Carregando…
                  </li>
                ))}
              </ul>
            )}
          </Section>

          <Section titulo="2. Pedido">
            <label htmlFor="pedido" className="sr-only">
              Pedido
            </label>
            <textarea
              id="pedido"
              value={input}
              onChange={(e) => setRequest(e.target.value)}
              rows={4}
              maxLength={4000}
              placeholder="Ex.: Compare os gastos destes deputados em 2025 por categoria e aponte as maiores diferenças."
              className="campo w-full"
            />
            <p className="suave mt-3 text-xs">Sugestões para interpretar os dados — clique para usar como ponto de partida:</p>
            <div className="mt-2 flex flex-col gap-3">
              {READY_REQUESTS.map((g) => (
                <div key={g.grupo}>
                  <div className="rotulo mb-1.5">{g.grupo}</div>
                  <div className="flex flex-wrap gap-1.5">
                    {g.itens.map((p) => (
                      <button key={p} type="button" onClick={() => setRequest(p)} className="chip text-left text-xs">
                        {p}
                      </button>
                    ))}
                  </div>
                </div>
              ))}
            </div>
          </Section>

          {mode === "gerar" && (
            <Result
              generation={generation}
              providerId={providerId}
              modelId={chosenModel}
              effort={claude ? effort : null}
              input={input.trim()}
              slices={slices}
              site={site}
              loggedIn={loggedIn}
              accounts={accounts}
              onCancel={() => cancel.current?.abort()}
            />
          )}
        </div>

        <aside className="flex flex-col gap-6">
          {mode === "levar" ? (
            <TakeawayPanel dataPackage={dataPackage} hasData={slices.length > 0} hasRequest={!!input.trim()} />
          ) : (
          <>
          <Section titulo="Provedor e chave">
            <div className="flex flex-col gap-2 text-sm">
              <Selection
                label="Provedor"
                all={null}
                value={providerId}
                onValueChange={(v) => switchProvider(v as ProviderId)}
                options={PROVIDERS.map((x) => ({ valor: x.id, texto: x.nome, detalhe: x.nome === x.empresa ? undefined : x.empresa }))}
              />
              <label htmlFor="chave" className="mt-1 font-medium">
                Chave de API
              </label>
              <div className="flex gap-1.5">
                <input
                  id="chave"
                  type={showKey ? "text" : "password"}
                  autoComplete="off"
                  spellCheck={false}
                  value={key}
                  onChange={(e) => setKey(e.target.value)}
                  placeholder={pv.exemploChave}
                  className="campo w-full min-w-0 font-mono text-xs"
                />
                <button type="button" onClick={() => setShowKey((v) => !v)} className="botao shrink-0 text-xs">
                  {showKey ? "Ocultar" : "Mostrar"}
                </button>
              </div>
              <label className="flex items-start gap-2">
                <input type="checkbox" checked={remember} onChange={(e) => setRemember(e.target.checked)} className="mt-0.5 accent-destaque-700" />
                <span>Lembrar neste navegador</span>
              </label>
              <p className="suave text-xs">
                A chave fica só no seu navegador e é enviada apenas {toProvider(pv)}.
                {remember
                  ? " Guardada neste navegador: extensões e quem usar este computador podem lê-la."
                  : " Ela é apagada ao fechar a aba."}
              </p>
              {key && (
                <button type="button" onClick={() => { setKey(""); setRemember(false); }} className="link self-start text-xs">
                  Apagar a chave deste navegador
                </button>
              )}
              <a href={pv.chaves} target="_blank" rel="noopener noreferrer" className="link text-xs">
                Criar uma chave {atProvider(pv)}
              </a>
            </div>
          </Section>

          <Section titulo="3. Modelo">
            <div className="flex flex-col gap-3 text-sm">
              {claude ? (
                <>
                  <Selection
                    label="Modelo"
                    all={null}
                    value={modelId}
                    onValueChange={setModelId}
                    options={MODELS.map((x) => ({ valor: x.id, texto: x.nome, detalhe: x.uso }))}
                  />
                  <Selection
                    label="Esforço"
                    all={null}
                    value={effort}
                    onValueChange={(v) => setEffort(v as Effort)}
                    options={EFFORTS.map((x) => ({ valor: x.valor, texto: x.titulo }))}
                  />
                </>
              ) : (
                <div className="flex flex-col gap-1.5">
                  <label htmlFor="modelo-livre" className="font-medium">
                    Modelo
                  </label>
                  <input
                    id="modelo-livre"
                    list="modelos-provedor"
                    autoComplete="off"
                    spellCheck={false}
                    value={freeModel}
                    onChange={(e) => setFreeModel(e.target.value)}
                    placeholder="Nome do modelo"
                    className="campo w-full font-mono text-xs"
                  />
                  <datalist id="modelos-provedor">
                    {modelList?.provedor === providerId && modelList.modelos.map((x) => <option key={x} value={x} />)}
                  </datalist>
                  <button type="button" onClick={loadModels} disabled={!key.trim() || listing} className="link self-start text-xs disabled:opacity-60">
                    {listing
                      ? "Carregando os modelos…"
                      : modelList?.provedor === providerId && modelList.modelos.length
                        ? `${modelList.modelos.length} modelos disponíveis na sua conta`
                        : "Ver os modelos disponíveis na sua conta"}
                  </button>
                  {listError && <p className="text-xs text-red-700 dark:text-red-300">{listError}</p>}
                </div>
              )}
              <Selection
                label="Tamanho máximo da resposta"
                all={null}
                value={String(maxTokens)}
                onValueChange={(v) => setMaxTokens(Number(v))}
                options={OUTPUTS.map((x) => ({ valor: String(x), texto: `${x.toLocaleString("pt-BR")} tokens` }))}
              />
              {claude && <p className="suave text-xs">Mais esforço tende a produzir respostas mais cuidadosas e consome mais tokens de saída.</p>}

              <div className="rounded-lg bg-slate-100 p-3 text-xs dark:bg-slate-800">
                <div className="flex justify-between gap-2">
                  <span>Entrada</span>
                  <span className="tabular-nums">
                    {currentCount != null ? `${currentCount.toLocaleString("pt-BR")} tokens` : `cerca de ${approximate.toLocaleString("pt-BR")} tokens`}
                  </span>
                </div>
                {claude ? (
                  <>
                    <div className="mt-1 flex justify-between gap-2">
                      <span>Custo máximo</span>
                      <span className="tabular-nums">{dollars(maxCost(m, currentCount ?? approximate, maxTokens))}</span>
                    </div>
                    <p className="suave mt-2">
                      US$ {m.entrada.toLocaleString("pt-BR")} por milhão de tokens de entrada e US$ {m.saida.toLocaleString("pt-BR")} de saída
                      {m.acima && ` (até ${m.acima.faixa.toLocaleString("pt-BR")} tokens de entrada)`}; preços de {PRICE_REVIEW.split("-").reverse().join("/")}. A
                      cobrança é feita pela Anthropic, na sua conta.
                    </p>
                  </>
                ) : (
                  <p className="suave mt-2">O custo segue a tabela de preços {fromProvider(pv)} para o modelo escolhido e é cobrado na sua conta.</p>
                )}
                {aboveCap && <p className="mt-2 font-medium text-red-700 dark:text-red-300">Dados grandes demais para um relatório. Remova algum recorte.</p>}
              </div>

              <div className="flex flex-wrap gap-2">
                {claude && (
                  <button type="button" onClick={estimate} disabled={!key.trim() || slices.length === 0 || counting || generating} className="botao disabled:opacity-60">
                    {counting ? "Contando…" : "Contar tokens"}
                  </button>
                )}
                <button type="button" onClick={send} disabled={!canSubmit} className="botao-primario disabled:opacity-60">
                  {generating ? "Gerando…" : "Gerar relatório"}
                </button>
              </div>
              {hydrated && !key.trim() && <p className="suave text-xs">Informe a chave de API para gerar.</p>}
              {hydrated && key.trim() && !chosenModel && <p className="suave text-xs">Informe o modelo para gerar.</p>}
            </div>
          </Section>
          </>
          )}
        </aside>
      </div>
    </>
  );
}

/**
 * Choice between the two usage modes, with one line explaining what each does. A radio group (radiogroup) with two
 * segments on the design's track; JavaScript only, like the rest of the page.
 */
function ModePicker({ mode: mode, onValueChange: onValueChange }: { mode: Mode; onValueChange: (m: Mode) => void }) {
  const options: { valor: Mode; titulo: string; detalhe: string }[] = [
    { valor: "levar", titulo: "Levar para outra IA", detalhe: "Copie ou baixe o conjunto pronto e cole no chat de IA que você já usa. Não precisa de chave de API." },
    { valor: "gerar", titulo: "Gerar aqui", detalhe: "Gere o relatório nesta página com a sua própria chave de API, no provedor que escolher." },
  ];
  const current = options.find((o) => o.valor === mode)!;
  return (
    <Section titulo="Como você quer usar os dados?">
      <div role="radiogroup" aria-label="Como você quer usar os dados?" className="trilho-segmentos max-w-lg">
        {options.map((o) => (
          <label key={o.valor} className="segmento">
            <input type="radio" name="modo-relatorio" className="sr-only" checked={mode === o.valor} onChange={() => onValueChange(o.valor)} />
            {o.titulo}
          </label>
        ))}
      </div>
      <p className="suave mt-3 text-sm text-pretty">{current.detalhe}</p>
    </Section>
  );
}

/**
 * "Levar para outra IA" mode: the bundle (instructions, data and request) ready to copy, download or paste into a
 * chat. Calls no provider and uses no key; what happens to the data afterwards is up to the service the person
 * chooses.
 */
function TakeawayPanel({ dataPackage: dataPackage, hasData: hasData, hasRequest: hasRequest }: { dataPackage: string; hasData: boolean; hasRequest: boolean }) {
  const [copied, setCopied] = useState(false);

  async function copy(): Promise<boolean> {
    try {
      await navigator.clipboard.writeText(dataPackage);
      setCopied(true);
      setTimeout(() => setCopied(false), 2500);
      return true;
    } catch {
      return false;
    }
  }

  function download() {
    const url = URL.createObjectURL(new Blob([dataPackage], { type: "text/markdown;charset=utf-8" }));
    const a = document.createElement("a");
    a.href = url;
    a.download = `dados-nexopublico-${new Date().toISOString().slice(0, 10)}.md`;
    a.click();
    URL.revokeObjectURL(url);
  }

  const tokens = approximateTokens(dataPackage);

  return (
    <Section titulo="Conjunto para enviar">
      {!hasData ? (
        <p className="suave text-sm">Escolha ao menos um conjunto de dados em “1. Dados” para montar o texto.</p>
      ) : (
        <div className="flex flex-col gap-3 text-sm">
          <p className="suave">
            Instruções do NexoPúblico, os dados escolhidos e o seu pedido, num texto só. Copie e cole no chat da IA que
            preferir.
          </p>

          <div className="flex flex-wrap gap-2">
            <button type="button" onClick={copy} className="botao-primario">
              <IconCopy /> {copied ? "Copiado" : "Copiar conjunto"}
            </button>
            <button type="button" onClick={download} className="botao">
              <IconDownload /> Baixar .md
            </button>
          </div>

          <div>
            <div className="rotulo mb-1.5">Abrir um chat e colar</div>
            <div className="flex flex-wrap gap-1.5">
              {AI_CHATS.map((c) => (
                <a key={c.nome} href={c.url} target="_blank" rel="noopener noreferrer" onClick={() => copy()} className="chip" title={`Copiar o conjunto e abrir o ${c.nome} em outra aba`}>
                  {c.nome} <IconExternal className="size-3" />
                </a>
              ))}
            </div>
            <p className="suave mt-1.5 text-xs">Ao abrir, o conjunto já fica copiado: cole no chat com Ctrl + V (⌘ + V no Mac).</p>
          </div>

          {!hasRequest && <p className="suave text-xs">Sem um pedido, o conjunto leva um lembrete no lugar; você pode descrever o relatório aqui ou direto no chat.</p>}

          <div className="rounded-lg bg-slate-100 p-3 text-xs dark:bg-slate-800">
            <div className="flex justify-between gap-2">
              <span>Tamanho aproximado</span>
              <span className="tabular-nums">cerca de {tokens.toLocaleString("pt-BR")} tokens</span>
            </div>
            <p className="suave mt-2">Modelos de chat têm um limite próprio de texto por mensagem; conjuntos muito grandes podem precisar de menos dados.</p>
          </div>

          <details>
            <summary className="link cursor-pointer text-xs">Ver o texto que será copiado</summary>
            <pre className="mt-2 max-h-80 overflow-auto rounded bg-slate-100 p-2 text-[11px] whitespace-pre-wrap dark:bg-slate-800">{dataPackage}</pre>
          </details>
        </div>
      )}
    </Section>
  );
}

/** Form to add a slice: type, target and, when applicable, the year. */
function SliceChoice({ years: years, onAdd: onAdd }: { years: number[]; onAdd: (key: string) => void }) {
  const refs = useReferences();
  const [kind, setKind] = useState<SliceKind>("deputado");
  const [target, setTarget] = useState("");
  const [ids, setIds] = useState<number[]>([]);
  const [year, setYear] = useState<number | null>(years[0] ?? null);
  const def = SLICE_KINDS.find((t) => t.tipo === kind)!;
  const byDeputy = kind === "deputado" || kind === "gastos-deputado";

  function add(value = target) {
    const key = buildKey(kind, kind === "comparacao" ? ids.join(",") : value.trim(), def.ano ? year : null);
    if (!readKey(key)) return;
    onAdd(key);
    setTarget("");
    setIds([]);
  }

  return (
    <div className="flex flex-col gap-3 text-sm">
      <div className="flex flex-wrap items-end gap-3">
        <Selection
          label="Tipo"
          all={null}
          value={kind}
          onValueChange={(v) => {
            setKind(v as SliceKind);
            setTarget("");
            setIds([]);
          }}
          options={SLICE_KINDS.map((t) => ({ valor: t.tipo, texto: t.titulo }))}
        />
        {def.ano && (
          <Selection
            label="Ano"
            all={null}
            value={year != null ? String(year) : ""}
            onValueChange={(v) => setYear(Number(v))}
            options={years.map((a) => ({ valor: String(a), texto: String(a) }))}
            colunas={4}
          />
        )}
      </div>

      {byDeputy && <DeputyPicker label="Deputado" onChoose={(id) => add(String(id))} />}

      {kind === "comparacao" && (
        <div className="flex flex-col gap-2">
          <DeputyPicker label="Deputados" remove={ids} onChoose={(id) => setIds((x) => (x.length < 4 ? [...x, id] : x))} />
          {ids.length > 0 && <p className="suave text-xs">{ids.length} escolhido(s). Ids: {ids.join(", ")}</p>}
          <div>
            <button type="button" onClick={() => add()} disabled={ids.length < 2} className="botao disabled:opacity-60">
              Adicionar comparação
            </button>
          </div>
        </div>
      )}

      {kind === "partido" && (
        <div className="flex flex-wrap items-end gap-2">
          <Selection
            label="Partido"
            visibleLabel={false}
            all="Escolha o partido"
            value={target}
            onValueChange={setTarget}
            options={refs.partidos.map((p) => ({ valor: String(p.id), texto: p.sigla ?? p.nome }))}
          />
          <button type="button" onClick={() => add()} disabled={!target} className="botao disabled:opacity-60">
            Adicionar
          </button>
        </div>
      )}

      {(kind === "votacao" || kind === "proposicao") && (
        <div className="flex flex-col gap-1">
          <label htmlFor="alvo-recorte" className="font-medium">
            {def.campo}
          </label>
          <div className="flex flex-wrap gap-2">
            <input id="alvo-recorte" value={target} onChange={(e) => setTarget(e.target.value)} placeholder={def.ajuda} className="campo w-64 max-w-full" />
            <button type="button" onClick={() => add()} disabled={!readKey(buildKey(kind, target.trim()))} className="botao disabled:opacity-60">
              Adicionar
            </button>
          </div>
        </div>
      )}

      {kind === "gastos" && (
        <div>
          <button type="button" onClick={() => add("")} className="botao">
            Adicionar
          </button>
        </div>
      )}
    </div>
  );
}

/** Text being generated or finished, with the identification, the appendix and the actions. */
function Result({
  generation: generation,
  providerId: providerId,
  modelId: modelId,
  effort: effort,
  input: input,
  slices: slices,
  site,
  loggedIn: loggedIn,
  accounts: accounts,
  onCancel: onCancel,
}: {
  generation: Generation;
  providerId: ProviderId;
  modelId: string;
  effort: Effort | null;
  input: string;
  slices: DataSlice[];
  site: string;
  loggedIn: boolean;
  accounts: boolean;
  onCancel: () => void;
}) {
  const save = useFetcher<typeof action>();
  const [copied, setCopied] = useState(false);
  const root = useRouteLoaderData<typeof rootLoader>("root");
  if (generation.estado === "ocioso") return null;

  const text = generation.estado === "gerando" ? generation.texto : generation.estado === "pronto" ? generation.resultado.texto : (generation.texto ?? "");
  const start = generation.estado === "erro" ? new Date().toISOString() : generation.inicio;
  const usedModel = generation.estado === "pronto" ? generation.resultado.modelo : modelId;
  const usage = generation.estado === "pronto" ? generation.resultado.uso : null;
  const identification = { modelo: usedModel, esforco: effort, data: start, provedor: providerId };
  const appendixData = { pedido: input, versaoSistema: SYSTEM_VERSION, recortes: slices, uso: usage, modeloId: usedModel, site, provedor: providerId };
  const md = doc(identification, text, appendixData);

  function download() {
    const url = URL.createObjectURL(new Blob([md], { type: "text/markdown;charset=utf-8" }));
    const a = document.createElement("a");
    a.href = url;
    a.download = `relatorio-nexopublico-${start.slice(0, 10)}.md`;
    a.click();
    URL.revokeObjectURL(url);
  }

  async function copy() {
    try {
      await navigator.clipboard.writeText(md);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      // No clipboard permission: the Baixar button is still available.
    }
  }

  function store() {
    const report = {
      pedido: input,
      titulo: input.slice(0, 120),
      recortes: slices.map((r) => ({ fonte: r.fonte, carga: r.carga })),
      modelo: registeredModel(providerId, usedModel),
      esforco: effort,
      versaoSistema: SYSTEM_VERSION,
      texto: md,
      uso: usage,
    };
    save.submit({ relatorio: JSON.stringify(report) }, { method: "post" });
  }

  return (
    <Section
      titulo="Relatório"
      actions={
        generation.estado === "gerando" ? (
          <button type="button" onClick={onCancel} className="botao text-xs">
            Cancelar
          </button>
        ) : text ? (
          <div className="flex flex-wrap gap-2 print:hidden">
            <button type="button" onClick={copy} className="botao text-xs">
              <IconCopy /> {copied ? "Copiado" : "Copiar"}
            </button>
            <button type="button" onClick={download} className="botao text-xs">
              <IconDownload /> Markdown
            </button>
            <button type="button" onClick={() => window.print()} className="botao text-xs">
              Imprimir ou PDF
            </button>
            {accounts && generation.estado === "pronto" && (loggedIn || root?.usuario) ? (
              <button type="button" onClick={store} disabled={save.state !== "idle" || save.data?.salvo != null} className="botao-primario text-xs disabled:opacity-60">
                {save.data?.salvo != null ? "Salvo" : save.state !== "idle" ? "Salvando…" : "Salvar na conta"}
              </button>
            ) : null}
          </div>
        ) : undefined
      }
    >
      {generation.estado === "erro" && <AccountMessage tone="erro">{generation.mensagem}</AccountMessage>}
      {generation.estado === "pronto" && generation.resultado.parada === "recusa" && (
        <AccountMessage tone="erro">O modelo recusou o pedido.{generation.resultado.motivoRecusa ? ` ${generation.resultado.motivoRecusa}` : ""}</AccountMessage>
      )}
      {generation.estado === "pronto" && generation.resultado.parada === "limite" && (
        <AccountMessage tone="erro">A resposta atingiu o tamanho máximo e foi cortada. Aumente o tamanho máximo e gere de novo.</AccountMessage>
      )}
      {save.data?.erro && <AccountMessage tone="erro">{save.data.erro}</AccountMessage>}
      {save.data?.salvo != null && (
        <AccountMessage tone="aviso">
          Salvo em{" "}
          <Link to={`/conta/relatorios/${save.data.salvo}`} className="link">
            Relatórios salvos
          </Link>
          .
        </AccountMessage>
      )}
      {(text || generation.estado === "gerando") && (
        <article className="mt-3" aria-live="polite" aria-busy={generation.estado === "gerando"}>
          <ReportText markdown={`${header(identification)}\n\n${text}${generation.estado === "gerando" ? " ▍" : ""}`} />
          {generation.estado === "pronto" && (
            <>
              <ReportText markdown={appendix(appendixData)} />
              {usage && providerId === "anthropic" && (
                <p className="suave mt-2 text-xs">
                  Respondido por {usedModel}; custo aproximado {dollars(cost(dadosModelo(usedModel), usage))}.
                </p>
              )}
            </>
          )}
        </article>
      )}
    </Section>
  );
}

export { ErrorBoundary } from "~/lib/rota";
