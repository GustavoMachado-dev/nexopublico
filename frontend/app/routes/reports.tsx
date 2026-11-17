import { useEffect, useMemo, useRef, useState } from "react";
import { Link, useFetcher, useRouteLoaderData } from "react-router";
import type { Route } from "./+types/reports";
import type { loader as rootLoader } from "~/root";
import { AccountMessage } from "~/components/account";
import { PageMeta } from "~/components/sharing";
import { IconDownload, IconCopy, IconExternal, IconClose } from "~/components/icons";
import { ReportText } from "~/components/report";
import { DeputyPicker } from "~/components/deputy-picker";
import { Selection } from "~/components/controls";
import { Section, PageTitle } from "~/components/ui";
import { field, callAccount, requireSameOrigin, readForm, problemMessage, sessionToken, requestUser } from "~/lib/account.server";
import { config } from "~/lib/config.server";
import { appendix, header, doc, buildData, aiPackage, approximateTokens, type DataSlice } from "~/lib/report/context";
import { cost, maxCost, dollars, EFFORTS, model as modelInfo, DEFAULT_MODEL, MODELS, PRICE_REVIEW, DEFAULT_OUTPUT, OUTPUTS, INPUT_CAP, type Effort } from "~/lib/report/models";
import { countTokens, generate, listModels, type Result } from "~/lib/report/provider";
import { toProvider, fromProvider, registeredModel, atProvider, provider as providerInfo, DEFAULT_PROVIDER, PROVIDERS, type ProviderId } from "~/lib/report/providers";
import { readKey, buildKey, SLICE_KINDS, type SliceKind } from "~/lib/report/slices";
import { REPORT_SYSTEM, SYSTEM_VERSION } from "~/lib/report/system";
import { useReferences } from "~/lib/use-references";
import { availableYears } from "~/server/references.server";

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
  return { initialSlices: initials, years: years, loggedIn: user != null, accounts: config.accounts, site: config.siteUrl ?? url.origin };
}

export async function action({ request }: Route.ActionArgs) {
  requireSameOrigin(request);
  const token = sessionToken(request);
  if (!token || !(await requestUser(request))) return { error: "Entre na sua conta para salvar relatórios." };
  const f = await readForm(request);
  let report: Record<string, unknown>;
  try {
    report = JSON.parse(field(f, "relatorio")) as Record<string, unknown>;
  } catch {
    return { error: "Relatório inválido." };
  }
  const r = await callAccount<{ id: number }>("/relatorios/salvar", { ...report, sessao: token });
  return r.ok ? { saved: r.data.id } : { error: problemMessage(r.problem) };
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
const READY_REQUESTS: readonly { group: string; items: readonly string[] }[] = [
  {
    group: "Resumo e interpretação",
    items: [
      "Resuma os dados em linguagem acessível, com os números principais e o que eles significam.",
      "Explique estes dados para quem não acompanha a Câmara, definindo cada métrica citada.",
      "Aponte os padrões e os pontos fora do comum nos dados, explicando a que se referem, sem avaliá-los.",
      "Liste três perguntas que estes dados permitem responder e responda cada uma com os números.",
      "Aponte o que estes dados não permitem afirmar, para evitar conclusões indevidas.",
    ],
  },
  {
    group: "Gastos da cota",
    items: [
      "Liste as categorias de gasto em ordem decrescente de valor, com a participação de cada uma no total.",
      "Monte uma tabela das categorias com valor total, número de lançamentos e valor médio por lançamento.",
      "Descreva a distribuição dos gastos entre as categorias e os principais fornecedores, quando houver.",
    ],
  },
  {
    group: "Comparação de deputados",
    items: [
      "Compare os deputados nas métricas e nos gastos por categoria e aponte as maiores diferenças, sem avaliá-las.",
      "Destaque em que cada deputado mais se distancia dos demais, dizendo a métrica e a diferença.",
      "Contextualize cada valor comparando-o com a mediana dos deputados do conjunto.",
    ],
  },
  {
    group: "Votações e proposições",
    items: [
      "Descreva a votação: resultado, placar, orientações e como cada partido votou.",
      "Aponte os partidos cujos votos divergiram da orientação da própria liderança.",
      "Descreva a tramitação da proposição em ordem cronológica e a situação atual.",
      "Explique, em linguagem simples, o que a proposição propõe e em que etapa está.",
    ],
  },
];

/*
 * Two usage modes. "copy": the bundle (instructions, data and request) is assembled here and copied or downloaded, to
 * paste into the AI chat the person already uses — no API key. "generate": the model call goes out from the browser with
 * the user's own key (the original flow). The mode is remembered for the next visit.
 */
type Mode = "copy" | "generate";
const STORED_MODE = "nexo:relatorio-modo";

/** Chat interfaces where the bundle can be pasted. Opening one is a plain navigation; no data leaves this page. */
const AI_CHATS: readonly { name: string; url: string }[] = [
  { name: "ChatGPT", url: "https://chatgpt.com/" },
  { name: "Claude", url: "https://claude.ai/new" },
  { name: "Gemini", url: "https://gemini.google.com/app" },
  { name: "Le Chat", url: "https://chat.mistral.ai/chat" },
  { name: "Grok", url: "https://grok.com/" },
  { name: "DeepSeek", url: "https://chat.deepseek.com/" },
];

type Generation =
  | { state: "idle" }
  | { state: "generating"; text: string; start: string }
  | { state: "ready"; result: Result; start: string }
  | { state: "error"; message: string; text?: string };

function readStoredKey(id: ProviderId): { key: string; remember: boolean } {
  try {
    const local = localStorage.getItem(storedKey(id));
    if (local) return { key: local, remember: true };
    return { key: sessionStorage.getItem(storedKey(id)) ?? "", remember: false };
  } catch {
    return { key: "", remember: false };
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
  const { initialSlices: initials, years: years, loggedIn: loggedIn, accounts: accounts, site } = loaderData;
  const [hydrated, setHydrated] = useState(false);
  const [mode, setMode] = useState<Mode>("copy");
  const [providerId, setProviderId] = useState<ProviderId>(DEFAULT_PROVIDER);
  const [freeModel, setFreeModel] = useState("");
  const [modelList, setModelList] = useState<{ provider: ProviderId; models: string[] } | null>(null);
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
  const [generation, setGeneration] = useState<Generation>({ state: "idle" });
  const cancel = useRef<AbortController | null>(null);

  useEffect(() => {
    const saved = readLocal(STORED_PROVIDER);
    const id = PROVIDERS.some((p) => p.id === saved) ? (saved as ProviderId) : DEFAULT_PROVIDER;
    switchProvider(id);
    if (readLocal(STORED_MODE) === "gerar") setMode("generate");
    setHydrated(true);
    initials.forEach((c) => add(c));
    // Only when the page opens.
  }, []);

  /** Switches mode: remembered for the next visit (empty for the default, so as not to clutter storage). */
  function switchMode(m: Mode) {
    setMode(m);
    writeLocal(STORED_MODE, m === "copy" ? "" : "gerar"); // stored value kept as it was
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
    setKey(g.key);
    setRemember(g.remember);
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
      setModelList({ provider: providerId, models: models });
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
  const m = modelInfo(modelId);
  const pv = providerInfo(providerId);
  const claude = providerId === "anthropic";
  const chosenModel = claude ? modelId : freeModel.trim();
  const providerRequest = { provider: providerId, apiKey: key.trim(), model: chosenModel, effort, maxTokens, data, request: input.trim() };
  const countBase = `${providerId}|${chosenModel}|${data}|${input.trim()}`;
  const currentCount = count?.base === countBase ? count.tokens : null;
  const approximate = approximateTokens(data + input);
  const aboveCap = (currentCount ?? approximate) > INPUT_CAP;
  const generating = generation.state === "generating";
  const canSubmit = hydrated && !!key.trim() && !!chosenModel && slices.length > 0 && !!input.trim() && !generating && !aboveCap;

  async function estimate() {
    setCounting(true);
    try {
      const tokens = await countTokens(providerRequest);
      if (tokens != null) setCount({ tokens, base: countBase });
    } catch (e) {
      setGeneration({ state: "error", message: (e as Error).message });
    } finally {
      setCounting(false);
    }
  }

  async function send() {
    const start = new Date().toISOString();
    const control = new AbortController();
    cancel.current = control;
    setGeneration({ state: "generating", text: "", start: start });
    try {
      const counted = currentCount ?? (await countTokens(providerRequest));
      if (counted != null) setCount({ tokens: counted, base: countBase });
      const tokens = counted ?? approximate;
      if (tokens > INPUT_CAP) {
        setGeneration({ state: "error", message: "Os dados escolhidos são grandes demais para um relatório. Remova algum recorte." });
        return;
      }
      const result = await generate(providerRequest, (text) => setGeneration({ state: "generating", text: text, start: start }), control.signal);
      setGeneration({ state: "ready", result: result, start: start });
    } catch (e) {
      setGeneration((g) => ({ state: "error", message: (e as Error).message, text: g.state === "generating" ? g.text : undefined }));
    } finally {
      cancel.current = null;
    }
  }

  return (
    <>
      <PageMeta title="Relatórios com IA" description="Reúna dados abertos da Câmara organizados pelo NexoPúblico e um pedido, e leve o conjunto para a IA da sua preferência: copie para colar em qualquer chat ou gere aqui com a sua chave de API." />
      <PageTitle
        title="Relatórios com IA"
        description="Escolha os dados, descreva o relatório e leve o conjunto para a IA da sua preferência. Copie o texto pronto para colar em qualquer chat (ChatGPT, Claude, Gemini e outros), sem chave, ou gere o relatório aqui mesmo com a sua chave de API."
        actions={
          loggedIn ? (
            <Link to="/conta/relatorios" className="btn">
              Relatórios salvos
            </Link>
          ) : undefined
        }
      />
      <noscript>
        <AccountMessage tone="error">Esta página precisa de JavaScript: o conjunto é montado e o texto é gerado no seu navegador.</AccountMessage>
      </noscript>

      <ModePicker mode={mode} onValueChange={switchMode} />

      <div className="mt-6 grid gap-6 xl:grid-cols-[minmax(0,3fr)_minmax(0,1fr)]">
        <div className="flex min-w-0 flex-col gap-5">
          <Section title="1. Dados">
            <SliceChoice years={years} onAdd={add} />
            {sliceError && (
              <div className="mt-3">
                <AccountMessage tone="error">{sliceError}</AccountMessage>
              </div>
            )}
            {(slices.length > 0 || loading.length > 0) && (
              <ul className="mt-4 divide-y divide-slate-200 rounded-lg border border-slate-200 dark:divide-slate-700 dark:border-slate-700">
                {slices.map((r) => (
                  <li key={r.chave} className="flex items-start justify-between gap-3 px-3 py-2.5 text-sm">
                    <div className="min-w-0">
                      <div className="font-medium">{r.rotulo}</div>
                      <div className="muted truncate text-xs">
                        {r.fonte}
                        {r.carga && ` · carga de ${r.carga.split("-").reverse().join("/")}`}
                      </div>
                      <details className="mt-1">
                        <summary className="muted cursor-pointer text-xs">Ver o que será enviado</summary>
                        <pre className="mt-1 max-h-60 overflow-auto rounded bg-slate-100 p-2 text-[11px] dark:bg-slate-800">{JSON.stringify(r.dados, null, 1)}</pre>
                      </details>
                    </div>
                    <button type="button" onClick={() => setSlices((rs) => rs.filter((x) => x.chave !== r.chave))} className="muted shrink-0 p-1 hover:text-red-700" aria-label={`Remover ${r.rotulo}`}>
                      <IconClose />
                    </button>
                  </li>
                ))}
                {loading.map((c) => (
                  <li key={c} className="muted px-3 py-2.5 text-sm">
                    Carregando…
                  </li>
                ))}
              </ul>
            )}
          </Section>

          <Section title="2. Pedido">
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
              className="field w-full"
            />
            <p className="muted mt-3 text-xs">Sugestões para interpretar os dados — clique para usar como ponto de partida:</p>
            <div className="mt-2 flex flex-col gap-3">
              {READY_REQUESTS.map((g) => (
                <div key={g.group}>
                  <div className="label mb-1.5">{g.group}</div>
                  <div className="flex flex-wrap gap-1.5">
                    {g.items.map((p) => (
                      <button key={p} type="button" onClick={() => setRequest(p)} className="chip text-left text-xs">
                        {p}
                      </button>
                    ))}
                  </div>
                </div>
              ))}
            </div>
          </Section>

          {mode === "generate" && (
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
          {mode === "copy" ? (
            <TakeawayPanel dataPackage={dataPackage} hasData={slices.length > 0} hasRequest={!!input.trim()} />
          ) : (
          <>
          <Section title="Provedor e chave">
            <div className="flex flex-col gap-2 text-sm">
              <Selection
                label="Provedor"
                all={null}
                value={providerId}
                onValueChange={(v) => switchProvider(v as ProviderId)}
                options={PROVIDERS.map((x) => ({ value: x.id, text: x.name, detail: x.name === x.company ? undefined : x.company }))}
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
                  placeholder={pv.keyExample}
                  className="field w-full min-w-0 font-mono text-xs"
                />
                <button type="button" onClick={() => setShowKey((v) => !v)} className="btn shrink-0 text-xs">
                  {showKey ? "Ocultar" : "Mostrar"}
                </button>
              </div>
              <label className="flex items-start gap-2">
                <input type="checkbox" checked={remember} onChange={(e) => setRemember(e.target.checked)} className="mt-0.5 accent-accent-700" />
                <span>Lembrar neste navegador</span>
              </label>
              <p className="muted text-xs">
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
              <a href={pv.keys} target="_blank" rel="noopener noreferrer" className="link text-xs">
                Criar uma chave {atProvider(pv)}
              </a>
            </div>
          </Section>

          <Section title="3. Modelo">
            <div className="flex flex-col gap-3 text-sm">
              {claude ? (
                <>
                  <Selection
                    label="Modelo"
                    all={null}
                    value={modelId}
                    onValueChange={setModelId}
                    options={MODELS.map((x) => ({ value: x.id, text: x.name, detail: x.usage }))}
                  />
                  <Selection
                    label="Esforço"
                    all={null}
                    value={effort}
                    onValueChange={(v) => setEffort(v as Effort)}
                    options={EFFORTS.map((x) => ({ value: x.value, text: x.title }))}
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
                    className="field w-full font-mono text-xs"
                  />
                  <datalist id="modelos-provedor">
                    {modelList?.provider === providerId && modelList.models.map((x) => <option key={x} value={x} />)}
                  </datalist>
                  <button type="button" onClick={loadModels} disabled={!key.trim() || listing} className="link self-start text-xs disabled:opacity-60">
                    {listing
                      ? "Carregando os modelos…"
                      : modelList?.provider === providerId && modelList.models.length
                        ? `${modelList.models.length} modelos disponíveis na sua conta`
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
                options={OUTPUTS.map((x) => ({ value: String(x), text: `${x.toLocaleString("pt-BR")} tokens` }))}
              />
              {claude && <p className="muted text-xs">Mais esforço tende a produzir respostas mais cuidadosas e consome mais tokens de saída.</p>}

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
                    <p className="muted mt-2">
                      US$ {m.entry.toLocaleString("pt-BR")} por milhão de tokens de entrada e US$ {m.output.toLocaleString("pt-BR")} de saída
                      {m.above && ` (até ${m.above.range.toLocaleString("pt-BR")} tokens de entrada)`}; preços de {PRICE_REVIEW.split("-").reverse().join("/")}. A
                      cobrança é feita pela Anthropic, na sua conta.
                    </p>
                  </>
                ) : (
                  <p className="muted mt-2">O custo segue a tabela de preços {fromProvider(pv)} para o modelo escolhido e é cobrado na sua conta.</p>
                )}
                {aboveCap && <p className="mt-2 font-medium text-red-700 dark:text-red-300">Dados grandes demais para um relatório. Remova algum recorte.</p>}
              </div>

              <div className="flex flex-wrap gap-2">
                {claude && (
                  <button type="button" onClick={estimate} disabled={!key.trim() || slices.length === 0 || counting || generating} className="btn disabled:opacity-60">
                    {counting ? "Contando…" : "Contar tokens"}
                  </button>
                )}
                <button type="button" onClick={send} disabled={!canSubmit} className="btn-primary disabled:opacity-60">
                  {generating ? "Gerando…" : "Gerar relatório"}
                </button>
              </div>
              {hydrated && !key.trim() && <p className="muted text-xs">Informe a chave de API para gerar.</p>}
              {hydrated && key.trim() && !chosenModel && <p className="muted text-xs">Informe o modelo para gerar.</p>}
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
  const options: { value: Mode; title: string; detail: string }[] = [
    { value: "copy", title: "Levar para outra IA", detail: "Copie ou baixe o conjunto pronto e cole no chat de IA que você já usa. Não precisa de chave de API." },
    { value: "generate", title: "Gerar aqui", detail: "Gere o relatório nesta página com a sua própria chave de API, no provedor que escolher." },
  ];
  const current = options.find((o) => o.value === mode)!;
  return (
    <Section title="Como você quer usar os dados?">
      <div role="radiogroup" aria-label="Como você quer usar os dados?" className="segment-track max-w-lg">
        {options.map((o) => (
          <label key={o.value} className="segment">
            <input type="radio" name="modo-relatorio" className="sr-only" checked={mode === o.value} onChange={() => onValueChange(o.value)} />
            {o.title}
          </label>
        ))}
      </div>
      <p className="muted mt-3 text-sm text-pretty">{current.detail}</p>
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
    <Section title="Conjunto para enviar">
      {!hasData ? (
        <p className="muted text-sm">Escolha ao menos um conjunto de dados em “1. Dados” para montar o texto.</p>
      ) : (
        <div className="flex flex-col gap-3 text-sm">
          <p className="muted">
            Instruções do NexoPúblico, os dados escolhidos e o seu pedido, num texto só. Copie e cole no chat da IA que
            preferir.
          </p>

          <div className="flex flex-wrap gap-2">
            <button type="button" onClick={copy} className="btn-primary">
              <IconCopy /> {copied ? "Copiado" : "Copiar conjunto"}
            </button>
            <button type="button" onClick={download} className="btn">
              <IconDownload /> Baixar .md
            </button>
          </div>

          <div>
            <div className="label mb-1.5">Abrir um chat e colar</div>
            <div className="flex flex-wrap gap-1.5">
              {AI_CHATS.map((c) => (
                <a key={c.name} href={c.url} target="_blank" rel="noopener noreferrer" onClick={() => copy()} className="chip" title={`Copiar o conjunto e abrir o ${c.name} em outra aba`}>
                  {c.name} <IconExternal className="size-3" />
                </a>
              ))}
            </div>
            <p className="muted mt-1.5 text-xs">Ao abrir, o conjunto já fica copiado: cole no chat com Ctrl + V (⌘ + V no Mac).</p>
          </div>

          {!hasRequest && <p className="muted text-xs">Sem um pedido, o conjunto leva um lembrete no lugar; você pode descrever o relatório aqui ou direto no chat.</p>}

          <div className="rounded-lg bg-slate-100 p-3 text-xs dark:bg-slate-800">
            <div className="flex justify-between gap-2">
              <span>Tamanho aproximado</span>
              <span className="tabular-nums">cerca de {tokens.toLocaleString("pt-BR")} tokens</span>
            </div>
            <p className="muted mt-2">Modelos de chat têm um limite próprio de texto por mensagem; conjuntos muito grandes podem precisar de menos dados.</p>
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
  const def = SLICE_KINDS.find((t) => t.kind === kind)!;
  const byDeputy = kind === "deputado" || kind === "gastos-deputado";

  function add(value = target) {
    const key = buildKey(kind, kind === "comparacao" ? ids.join(",") : value.trim(), def.year ? year : null);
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
          options={SLICE_KINDS.map((t) => ({ value: t.kind, text: t.title }))}
        />
        {def.year && (
          <Selection
            label="Ano"
            all={null}
            value={year != null ? String(year) : ""}
            onValueChange={(v) => setYear(Number(v))}
            options={years.map((a) => ({ value: String(a), text: String(a) }))}
            columns={4}
          />
        )}
      </div>

      {byDeputy && <DeputyPicker label="Deputado" onChoose={(id) => add(String(id))} />}

      {kind === "comparacao" && (
        <div className="flex flex-col gap-2">
          <DeputyPicker label="Deputados" remove={ids} onChoose={(id) => setIds((x) => (x.length < 4 ? [...x, id] : x))} />
          {ids.length > 0 && <p className="muted text-xs">{ids.length} escolhido(s). Ids: {ids.join(", ")}</p>}
          <div>
            <button type="button" onClick={() => add()} disabled={ids.length < 2} className="btn disabled:opacity-60">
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
            options={refs.partidos.map((p) => ({ value: String(p.id), text: p.sigla ?? p.nome }))}
          />
          <button type="button" onClick={() => add()} disabled={!target} className="btn disabled:opacity-60">
            Adicionar
          </button>
        </div>
      )}

      {(kind === "votacao" || kind === "proposicao") && (
        <div className="flex flex-col gap-1">
          <label htmlFor="alvo-recorte" className="font-medium">
            {def.field}
          </label>
          <div className="flex flex-wrap gap-2">
            <input id="alvo-recorte" value={target} onChange={(e) => setTarget(e.target.value)} placeholder={def.help} className="field w-64 max-w-full" />
            <button type="button" onClick={() => add()} disabled={!readKey(buildKey(kind, target.trim()))} className="btn disabled:opacity-60">
              Adicionar
            </button>
          </div>
        </div>
      )}

      {kind === "gastos" && (
        <div>
          <button type="button" onClick={() => add("")} className="btn">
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
  if (generation.state === "idle") return null;

  const text = generation.state === "generating" ? generation.text : generation.state === "ready" ? generation.result.text : (generation.text ?? "");
  const start = generation.state === "error" ? new Date().toISOString() : generation.start;
  const usedModel = generation.state === "ready" ? generation.result.model : modelId;
  const usage = generation.state === "ready" ? generation.result.usage : null;
  const identification = { model: usedModel, effort, data: start, provider: providerId };
  const appendixData = { request: input, systemVersion: SYSTEM_VERSION, slices, usage, modelId: usedModel, site, provider: providerId };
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
      input: input,
      title: input.slice(0, 120),
      slices: slices.map((r) => ({ source: r.fonte, load: r.carga })),
      model: registeredModel(providerId, usedModel),
      effort: effort,
      systemVersion: SYSTEM_VERSION,
      text: md,
      usage: usage,
    };
    save.submit({ report: JSON.stringify(report) }, { method: "post" });
  }

  return (
    <Section
      title="Relatório"
      actions={
        generation.state === "generating" ? (
          <button type="button" onClick={onCancel} className="btn text-xs">
            Cancelar
          </button>
        ) : text ? (
          <div className="flex flex-wrap gap-2 print:hidden">
            <button type="button" onClick={copy} className="btn text-xs">
              <IconCopy /> {copied ? "Copiado" : "Copiar"}
            </button>
            <button type="button" onClick={download} className="btn text-xs">
              <IconDownload /> Markdown
            </button>
            <button type="button" onClick={() => window.print()} className="btn text-xs">
              Imprimir ou PDF
            </button>
            {accounts && generation.state === "ready" && (loggedIn || root?.user) ? (
              <button type="button" onClick={store} disabled={save.state !== "idle" || save.data?.saved != null} className="btn-primary text-xs disabled:opacity-60">
                {save.data?.saved != null ? "Salvo" : save.state !== "idle" ? "Salvando…" : "Salvar na conta"}
              </button>
            ) : null}
          </div>
        ) : undefined
      }
    >
      {generation.state === "error" && <AccountMessage tone="error">{generation.message}</AccountMessage>}
      {generation.state === "ready" && generation.result.stalled === "refusal" && (
        <AccountMessage tone="error">O modelo recusou o pedido.{generation.result.rejectionReason ? ` ${generation.result.rejectionReason}` : ""}</AccountMessage>
      )}
      {generation.state === "ready" && generation.result.stalled === "limit" && (
        <AccountMessage tone="error">A resposta atingiu o tamanho máximo e foi cortada. Aumente o tamanho máximo e gere de novo.</AccountMessage>
      )}
      {save.data?.error && <AccountMessage tone="error">{save.data.error}</AccountMessage>}
      {save.data?.saved != null && (
        <AccountMessage tone="warning">
          Salvo em{" "}
          <Link to={`/conta/relatorios/${save.data.saved}`} className="link">
            Relatórios salvos
          </Link>
          .
        </AccountMessage>
      )}
      {(text || generation.state === "generating") && (
        <article className="mt-3" aria-live="polite" aria-busy={generation.state === "generating"}>
          <ReportText markdown={`${header(identification)}\n\n${text}${generation.state === "generating" ? " ▍" : ""}`} />
          {generation.state === "ready" && (
            <>
              <ReportText markdown={appendix(appendixData)} />
              {usage && providerId === "anthropic" && (
                <p className="muted mt-2 text-xs">
                  Respondido por {usedModel}; custo aproximado {dollars(cost(modelInfo(usedModel), usage))}.
                </p>
              )}
            </>
          )}
        </article>
      )}
    </Section>
  );
}

export { ErrorBoundary } from "~/lib/route";
