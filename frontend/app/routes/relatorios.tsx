import { useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { Link, useFetcher, useRouteLoaderData } from "react-router";
import type { Route } from "./+types/relatorios";
import type { loader as rootLoader } from "~/root";
import { MensagemConta } from "~/components/conta";
import { MetaPagina } from "~/components/compartilhamento";
import { IconeBaixar, IconeCopiar, IconeFechar } from "~/components/icones";
import { TextoRelatorio } from "~/components/relatorio";
import { SeletorDeputado } from "~/components/seletor-deputado";
import { Secao, TituloPagina } from "~/components/ui";
import { campo, chamarConta, exigirMesmaOrigem, lerFormulario, mensagemDoProblema, tokenDaSessao, usuarioDaRequisicao } from "~/lib/conta.server";
import { config } from "~/lib/config.server";
import { apendice, cabecalho, documento, montarDados, tokensAproximados, type Recorte } from "~/lib/relatorio/contexto";
import { custo, custoMaximo, dolares, ESFORCOS, modelo as dadosModelo, MODELO_PADRAO, MODELOS, REVISAO_PRECOS, SAIDA_PADRAO, SAIDAS, TETO_ENTRADA, type Esforco } from "~/lib/relatorio/modelos";
import { contarTokens, gerar, type Resultado } from "~/lib/relatorio/provedor";
import { lerChave, montarChave, TIPOS_RECORTE, type TipoRecorte } from "~/lib/relatorio/recortes";
import { VERSAO_SISTEMA } from "~/lib/relatorio/sistema";
import { useReferencias } from "~/lib/use-referencias";
import { anosDisponiveis } from "~/server/referencias.server";

/*
 * Relatórios com IA usando a chave de API do próprio usuário (docs/spec-contas-ia-infra.md, C4). Exige
 * JavaScript: a chamada ao modelo sai do navegador, direto para a Anthropic, e a chave não passa pelo NexoPúblico.
 * Só esta página tem api.anthropic.com no connect-src da CSP (Caddyfile); por isso os links para cá recarregam o
 * documento (reloadDocument), para que a página venha com a CSP dela.
 *
 * A action só salva o relatório pronto na conta (sem a chave e sem os dados enviados, só a origem deles).
 */

export async function loader({ request }: Route.LoaderArgs) {
  const url = new URL(request.url);
  const iniciais = url.searchParams.getAll("recorte").filter((c) => lerChave(c) != null).slice(0, 10);
  const [anos, usuario] = await Promise.all([anosDisponiveis("despesas"), usuarioDaRequisicao(request)]);
  return { iniciais, anos, logado: usuario != null, contas: config.contas, site: config.siteUrl ?? url.origin };
}

export async function action({ request }: Route.ActionArgs) {
  exigirMesmaOrigem(request);
  const token = tokenDaSessao(request);
  if (!token || !(await usuarioDaRequisicao(request))) return { erro: "Entre na sua conta para salvar relatórios." };
  const f = await lerFormulario(request);
  let relatorio: Record<string, unknown>;
  try {
    relatorio = JSON.parse(campo(f, "relatorio")) as Record<string, unknown>;
  } catch {
    return { erro: "Relatório inválido." };
  }
  const r = await chamarConta<{ id: number }>("/relatorios/salvar", { ...relatorio, sessao: token });
  return r.ok ? { salvo: r.dados.id } : { erro: mensagemDoProblema(r.problema) };
}

const CHAVE_ARMAZENADA = "nexo:chave-anthropic";

const PEDIDOS_PRONTOS = [
  "Resuma os dados em linguagem acessível, com os números principais e o que eles significam.",
  "Compare os deputados nas métricas e nos gastos por categoria e aponte as maiores diferenças, sem avaliá-las.",
  "Descreva a votação: resultado, placar, orientações e como cada partido votou.",
  "Descreva a tramitação da proposição em ordem cronológica e a situação atual.",
  "Liste as categorias de gasto em ordem decrescente de valor, com a participação de cada uma no total.",
];

type Geracao =
  | { estado: "ocioso" }
  | { estado: "gerando"; texto: string; inicio: string }
  | { estado: "pronto"; resultado: Resultado; inicio: string }
  | { estado: "erro"; mensagem: string; texto?: string };

function lerChaveGuardada(): { chave: string; lembrar: boolean } {
  try {
    const local = localStorage.getItem(CHAVE_ARMAZENADA);
    if (local) return { chave: local, lembrar: true };
    return { chave: sessionStorage.getItem(CHAVE_ARMAZENADA) ?? "", lembrar: false };
  } catch {
    return { chave: "", lembrar: false };
  }
}

function guardarChave(chave: string, lembrar: boolean) {
  try {
    localStorage.removeItem(CHAVE_ARMAZENADA);
    sessionStorage.removeItem(CHAVE_ARMAZENADA);
    if (chave) (lembrar ? localStorage : sessionStorage).setItem(CHAVE_ARMAZENADA, chave);
  } catch {
    // Armazenamento bloqueado: a chave fica só na memória desta página.
  }
}

export default function Relatorios({ loaderData }: Route.ComponentProps) {
  const { iniciais, anos, logado, contas, site } = loaderData;
  const [hidratado, setHidratado] = useState(false);
  const [chave, setChave] = useState("");
  const [lembrar, setLembrar] = useState(false);
  const [mostrarChave, setMostrarChave] = useState(false);
  const [recortes, setRecortes] = useState<Recorte[]>([]);
  const [carregando, setCarregando] = useState<string[]>([]);
  const [erroRecorte, setErroRecorte] = useState<string | null>(null);
  const [pedido, setPedido] = useState("");
  const [modeloId, setModeloId] = useState(MODELO_PADRAO);
  const [esforco, setEsforco] = useState<Esforco>("medium");
  const [maxTokens, setMaxTokens] = useState<number>(SAIDA_PADRAO);
  const [contagem, setContagem] = useState<{ tokens: number; base: string } | null>(null);
  const [contando, setContando] = useState(false);
  const [geracao, setGeracao] = useState<Geracao>({ estado: "ocioso" });
  const cancelar = useRef<AbortController | null>(null);

  useEffect(() => {
    const g = lerChaveGuardada();
    setChave(g.chave);
    setLembrar(g.lembrar);
    setHidratado(true);
    iniciais.forEach((c) => adicionar(c));
    // Só ao abrir a página.
  }, []);

  useEffect(() => {
    if (hidratado) guardarChave(chave.trim(), lembrar);
  }, [chave, lembrar, hidratado]);

  async function adicionar(chaveRecorte: string) {
    setErroRecorte(null);
    if (recortes.some((r) => r.chave === chaveRecorte) || carregando.includes(chaveRecorte)) return;
    setCarregando((c) => [...c, chaveRecorte]);
    try {
      const resposta = await fetch(`/relatorios/dados?chave=${encodeURIComponent(chaveRecorte)}`);
      const corpo = (await resposta.json()) as Recorte | { erro: string };
      if ("erro" in corpo) setErroRecorte(corpo.erro);
      else setRecortes((rs) => (rs.some((r) => r.chave === corpo.chave) ? rs : [...rs, corpo]));
    } catch {
      setErroRecorte("Não foi possível obter os dados agora. Tente de novo.");
    } finally {
      setCarregando((c) => c.filter((x) => x !== chaveRecorte));
    }
  }

  const dados = useMemo(() => montarDados(recortes), [recortes]);
  const m = dadosModelo(modeloId);
  const pedidoProvedor = { chave: chave.trim(), modelo: modeloId, esforco, maxTokens, dados, pedido: pedido.trim() };
  const baseContagem = `${modeloId}|${dados}|${pedido.trim()}`;
  const contagemAtual = contagem?.base === baseContagem ? contagem.tokens : null;
  const aproximado = tokensAproximados(dados + pedido);
  const acimaDoTeto = (contagemAtual ?? aproximado) > TETO_ENTRADA;
  const gerando = geracao.estado === "gerando";
  const podeEnviar = hidratado && !!chave.trim() && recortes.length > 0 && !!pedido.trim() && !gerando && !acimaDoTeto;

  async function estimar() {
    setContando(true);
    try {
      setContagem({ tokens: await contarTokens(pedidoProvedor), base: baseContagem });
    } catch (e) {
      setGeracao({ estado: "erro", mensagem: (e as Error).message });
    } finally {
      setContando(false);
    }
  }

  async function enviar() {
    const inicio = new Date().toISOString();
    const controle = new AbortController();
    cancelar.current = controle;
    setGeracao({ estado: "gerando", texto: "", inicio });
    try {
      const tokens = contagemAtual ?? (await contarTokens(pedidoProvedor));
      setContagem({ tokens, base: baseContagem });
      if (tokens > TETO_ENTRADA) {
        setGeracao({ estado: "erro", mensagem: "Os dados escolhidos são grandes demais para um relatório. Remova algum recorte." });
        return;
      }
      const resultado = await gerar(pedidoProvedor, (texto) => setGeracao({ estado: "gerando", texto, inicio }), controle.signal);
      setGeracao({ estado: "pronto", resultado, inicio });
    } catch (e) {
      setGeracao((g) => ({ estado: "erro", mensagem: (e as Error).message, texto: g.estado === "gerando" ? g.texto : undefined }));
    } finally {
      cancelar.current = null;
    }
  }

  return (
    <>
      <MetaPagina titulo="Relatórios com IA" descricao="Relatórios gerados por modelo de linguagem a partir dos dados do NexoPúblico, com a sua chave de API." />
      <TituloPagina
        titulo="Relatórios com IA"
        descricao="Escolha os dados, descreva o relatório e gere o texto com um modelo da Anthropic, usando a sua própria chave de API."
        acoes={
          logado ? (
            <Link to="/conta/relatorios" className="botao">
              Relatórios salvos
            </Link>
          ) : undefined
        }
      />
      <noscript>
        <MensagemConta tom="erro">Esta página precisa de JavaScript: o texto é gerado no seu navegador.</MensagemConta>
      </noscript>

      <div className="grid gap-6 xl:grid-cols-[minmax(0,3fr)_minmax(0,1fr)]">
        <div className="flex min-w-0 flex-col gap-5">
          <Secao titulo="1. Dados">
            <EscolhaRecorte anos={anos} aoAdicionar={adicionar} />
            {erroRecorte && (
              <div className="mt-3">
                <MensagemConta tom="erro">{erroRecorte}</MensagemConta>
              </div>
            )}
            {(recortes.length > 0 || carregando.length > 0) && (
              <ul className="mt-4 divide-y divide-slate-200 rounded-lg border border-slate-200 dark:divide-slate-700 dark:border-slate-700">
                {recortes.map((r) => (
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
                    <button type="button" onClick={() => setRecortes((rs) => rs.filter((x) => x.chave !== r.chave))} className="suave shrink-0 p-1 hover:text-red-700" aria-label={`Remover ${r.rotulo}`}>
                      <IconeFechar />
                    </button>
                  </li>
                ))}
                {carregando.map((c) => (
                  <li key={c} className="suave px-3 py-2.5 text-sm">
                    Carregando…
                  </li>
                ))}
              </ul>
            )}
          </Secao>

          <Secao titulo="2. Pedido">
            <label htmlFor="pedido" className="sr-only">
              Pedido
            </label>
            <textarea
              id="pedido"
              value={pedido}
              onChange={(e) => setPedido(e.target.value)}
              rows={4}
              maxLength={4000}
              placeholder="Ex.: Compare os gastos destes deputados em 2025 por categoria e aponte as maiores diferenças."
              className="campo w-full"
            />
            <div className="mt-2 flex flex-wrap gap-1.5">
              {PEDIDOS_PRONTOS.map((p) => (
                <button key={p} type="button" onClick={() => setPedido(p)} className="chip text-left text-xs">
                  {p}
                </button>
              ))}
            </div>
          </Secao>

          <Resultado
            geracao={geracao}
            modeloId={modeloId}
            esforco={esforco}
            pedido={pedido.trim()}
            recortes={recortes}
            site={site}
            logado={logado}
            contas={contas}
            aoCancelar={() => cancelar.current?.abort()}
          />
        </div>

        <aside className="flex flex-col gap-6">
          <Secao titulo="Chave de API">
            <div className="flex flex-col gap-2 text-sm">
              <label htmlFor="chave" className="font-medium">
                Chave da Anthropic
              </label>
              <div className="flex gap-1.5">
                <input
                  id="chave"
                  type={mostrarChave ? "text" : "password"}
                  autoComplete="off"
                  spellCheck={false}
                  value={chave}
                  onChange={(e) => setChave(e.target.value)}
                  placeholder="sk-ant-…"
                  className="campo w-full min-w-0 font-mono text-xs"
                />
                <button type="button" onClick={() => setMostrarChave((v) => !v)} className="botao shrink-0 text-xs">
                  {mostrarChave ? "Ocultar" : "Mostrar"}
                </button>
              </div>
              <label className="flex items-start gap-2">
                <input type="checkbox" checked={lembrar} onChange={(e) => setLembrar(e.target.checked)} className="mt-0.5 accent-destaque-700" />
                <span>Lembrar neste navegador</span>
              </label>
              <p className="suave text-xs">
                A chave fica só no seu navegador e é enviada apenas à Anthropic.
                {lembrar
                  ? " Guardada neste navegador: extensões e quem usar este computador podem lê-la."
                  : " Ela é apagada ao fechar a aba."}
              </p>
              {chave && (
                <button type="button" onClick={() => { setChave(""); setLembrar(false); }} className="link self-start text-xs">
                  Apagar a chave deste navegador
                </button>
              )}
              <a href="https://console.anthropic.com/settings/keys" target="_blank" rel="noopener noreferrer" className="link text-xs">
                Obter uma chave na Anthropic
              </a>
            </div>
          </Secao>

          <Secao titulo="3. Modelo">
            <div className="flex flex-col gap-3 text-sm">
              <Campo rotulo="Modelo" id="modelo">
                <select id="modelo" value={modeloId} onChange={(e) => setModeloId(e.target.value)} className="campo w-full">
                  {MODELOS.map((x) => (
                    <option key={x.id} value={x.id}>
                      {x.nome} — {x.uso}
                    </option>
                  ))}
                </select>
              </Campo>
              <Campo rotulo="Esforço" id="esforco">
                <select id="esforco" value={esforco} onChange={(e) => setEsforco(e.target.value as Esforco)} className="campo w-full">
                  {ESFORCOS.map((x) => (
                    <option key={x.valor} value={x.valor}>
                      {x.titulo}
                    </option>
                  ))}
                </select>
              </Campo>
              <Campo rotulo="Tamanho máximo da resposta" id="saida">
                <select id="saida" value={maxTokens} onChange={(e) => setMaxTokens(Number(e.target.value))} className="campo w-full">
                  {SAIDAS.map((x) => (
                    <option key={x} value={x}>
                      {x.toLocaleString("pt-BR")} tokens
                    </option>
                  ))}
                </select>
              </Campo>
              <p className="suave text-xs">Mais esforço tende a produzir respostas mais cuidadosas e consome mais tokens de saída.</p>

              <div className="rounded-lg bg-slate-100 p-3 text-xs dark:bg-slate-800">
                <div className="flex justify-between gap-2">
                  <span>Entrada</span>
                  <span className="tabular-nums">
                    {contagemAtual != null ? `${contagemAtual.toLocaleString("pt-BR")} tokens` : `cerca de ${aproximado.toLocaleString("pt-BR")} tokens`}
                  </span>
                </div>
                <div className="mt-1 flex justify-between gap-2">
                  <span>Custo máximo</span>
                  <span className="tabular-nums">{dolares(custoMaximo(m, contagemAtual ?? aproximado, maxTokens))}</span>
                </div>
                <p className="suave mt-2">
                  US$ {m.entrada.toLocaleString("pt-BR")} por milhão de tokens de entrada e US$ {m.saida.toLocaleString("pt-BR")} de saída
                  {m.acima && ` (até ${m.acima.faixa.toLocaleString("pt-BR")} tokens de entrada)`}; preços de {REVISAO_PRECOS.split("-").reverse().join("/")}. A
                  cobrança é feita pela Anthropic, na sua conta.
                </p>
                {acimaDoTeto && <p className="mt-2 font-medium text-red-700 dark:text-red-300">Dados grandes demais para um relatório. Remova algum recorte.</p>}
              </div>

              <div className="flex flex-wrap gap-2">
                <button type="button" onClick={estimar} disabled={!chave.trim() || recortes.length === 0 || contando || gerando} className="botao disabled:opacity-60">
                  {contando ? "Contando…" : "Contar tokens"}
                </button>
                <button type="button" onClick={enviar} disabled={!podeEnviar} className="botao-primario disabled:opacity-60">
                  {gerando ? "Gerando…" : "Gerar relatório"}
                </button>
              </div>
              {hidratado && !chave.trim() && <p className="suave text-xs">Informe a chave de API para gerar.</p>}
            </div>
          </Secao>
        </aside>
      </div>
    </>
  );
}

function Campo({ rotulo, id, children }: { rotulo: string; id: string; children: ReactNode }) {
  return (
    <div className="flex flex-col gap-1">
      <label htmlFor={id} className="font-medium">
        {rotulo}
      </label>
      {children}
    </div>
  );
}

/** Formulário para acrescentar um recorte: tipo, alvo e, quando cabe, o ano. */
function EscolhaRecorte({ anos, aoAdicionar }: { anos: number[]; aoAdicionar: (chave: string) => void }) {
  const refs = useReferencias();
  const [tipo, setTipo] = useState<TipoRecorte>("deputado");
  const [alvo, setAlvo] = useState("");
  const [ids, setIds] = useState<number[]>([]);
  const [ano, setAno] = useState<number | null>(anos[0] ?? null);
  const def = TIPOS_RECORTE.find((t) => t.tipo === tipo)!;
  const porDeputado = tipo === "deputado" || tipo === "gastos-deputado";

  function adicionar(valor = alvo) {
    const chave = montarChave(tipo, tipo === "comparacao" ? ids.join(",") : valor.trim(), def.ano ? ano : null);
    if (!lerChave(chave)) return;
    aoAdicionar(chave);
    setAlvo("");
    setIds([]);
  }

  return (
    <div className="flex flex-col gap-3 text-sm">
      <div className="flex flex-wrap items-end gap-3">
        <div className="flex flex-col gap-1">
          <label htmlFor="tipo-recorte" className="font-medium">
            Tipo
          </label>
          <select id="tipo-recorte" value={tipo} onChange={(e) => { setTipo(e.target.value as TipoRecorte); setAlvo(""); setIds([]); }} className="campo">
            {TIPOS_RECORTE.map((t) => (
              <option key={t.tipo} value={t.tipo}>
                {t.titulo}
              </option>
            ))}
          </select>
        </div>
        {def.ano && (
          <div className="flex flex-col gap-1">
            <label htmlFor="ano-recorte" className="font-medium">
              Ano
            </label>
            <select id="ano-recorte" value={ano ?? ""} onChange={(e) => setAno(Number(e.target.value))} className="campo">
              {anos.map((a) => (
                <option key={a} value={a}>
                  {a}
                </option>
              ))}
            </select>
          </div>
        )}
      </div>

      {porDeputado && <SeletorDeputado rotulo="Deputado" aoEscolher={(id) => adicionar(String(id))} />}

      {tipo === "comparacao" && (
        <div className="flex flex-col gap-2">
          <SeletorDeputado rotulo="Deputados" excluir={ids} aoEscolher={(id) => setIds((x) => (x.length < 4 ? [...x, id] : x))} />
          {ids.length > 0 && <p className="suave text-xs">{ids.length} escolhido(s). Ids: {ids.join(", ")}</p>}
          <div>
            <button type="button" onClick={() => adicionar()} disabled={ids.length < 2} className="botao disabled:opacity-60">
              Adicionar comparação
            </button>
          </div>
        </div>
      )}

      {tipo === "partido" && (
        <div className="flex flex-wrap items-end gap-2">
          <select aria-label="Partido" value={alvo} onChange={(e) => setAlvo(e.target.value)} className="campo">
            <option value="">Escolha o partido</option>
            {refs.partidos.map((p) => (
              <option key={p.id} value={p.id}>
                {p.sigla ?? p.nome}
              </option>
            ))}
          </select>
          <button type="button" onClick={() => adicionar()} disabled={!alvo} className="botao disabled:opacity-60">
            Adicionar
          </button>
        </div>
      )}

      {(tipo === "votacao" || tipo === "proposicao") && (
        <div className="flex flex-col gap-1">
          <label htmlFor="alvo-recorte" className="font-medium">
            {def.campo}
          </label>
          <div className="flex flex-wrap gap-2">
            <input id="alvo-recorte" value={alvo} onChange={(e) => setAlvo(e.target.value)} placeholder={def.ajuda} className="campo w-64 max-w-full" />
            <button type="button" onClick={() => adicionar()} disabled={!lerChave(montarChave(tipo, alvo.trim()))} className="botao disabled:opacity-60">
              Adicionar
            </button>
          </div>
        </div>
      )}

      {tipo === "gastos" && (
        <div>
          <button type="button" onClick={() => adicionar("")} className="botao">
            Adicionar
          </button>
        </div>
      )}
    </div>
  );
}

/** Texto em geração ou pronto, com a identificação, o apêndice e as ações. */
function Resultado({
  geracao,
  modeloId,
  esforco,
  pedido,
  recortes,
  site,
  logado,
  contas,
  aoCancelar,
}: {
  geracao: Geracao;
  modeloId: string;
  esforco: Esforco;
  pedido: string;
  recortes: Recorte[];
  site: string;
  logado: boolean;
  contas: boolean;
  aoCancelar: () => void;
}) {
  const salvar = useFetcher<typeof action>();
  const [copiado, setCopiado] = useState(false);
  const raiz = useRouteLoaderData<typeof rootLoader>("root");
  if (geracao.estado === "ocioso") return null;

  const texto = geracao.estado === "gerando" ? geracao.texto : geracao.estado === "pronto" ? geracao.resultado.texto : (geracao.texto ?? "");
  const inicio = geracao.estado === "erro" ? new Date().toISOString() : geracao.inicio;
  const modeloUsado = geracao.estado === "pronto" ? geracao.resultado.modelo : modeloId;
  const uso = geracao.estado === "pronto" ? geracao.resultado.uso : null;
  const identificacao = { modelo: modeloUsado, esforco, data: inicio };
  const dadosApendice = { pedido, versaoSistema: VERSAO_SISTEMA, recortes, uso, modeloId: modeloUsado, site };
  const md = documento(identificacao, texto, dadosApendice);

  function baixar() {
    const url = URL.createObjectURL(new Blob([md], { type: "text/markdown;charset=utf-8" }));
    const a = document.createElement("a");
    a.href = url;
    a.download = `relatorio-nexopublico-${inicio.slice(0, 10)}.md`;
    a.click();
    URL.revokeObjectURL(url);
  }

  async function copiar() {
    try {
      await navigator.clipboard.writeText(md);
      setCopiado(true);
      setTimeout(() => setCopiado(false), 2000);
    } catch {
      // Sem permissão para a área de transferência: o botão Baixar continua disponível.
    }
  }

  function guardar() {
    const relatorio = {
      pedido,
      titulo: pedido.slice(0, 120),
      recortes: recortes.map((r) => ({ fonte: r.fonte, carga: r.carga })),
      modelo: modeloUsado,
      esforco,
      versaoSistema: VERSAO_SISTEMA,
      texto: md,
      uso,
    };
    salvar.submit({ relatorio: JSON.stringify(relatorio) }, { method: "post" });
  }

  return (
    <Secao
      titulo="Relatório"
      acoes={
        geracao.estado === "gerando" ? (
          <button type="button" onClick={aoCancelar} className="botao text-xs">
            Cancelar
          </button>
        ) : texto ? (
          <div className="flex flex-wrap gap-2 print:hidden">
            <button type="button" onClick={copiar} className="botao text-xs">
              <IconeCopiar /> {copiado ? "Copiado" : "Copiar"}
            </button>
            <button type="button" onClick={baixar} className="botao text-xs">
              <IconeBaixar /> Markdown
            </button>
            <button type="button" onClick={() => window.print()} className="botao text-xs">
              Imprimir ou PDF
            </button>
            {contas && geracao.estado === "pronto" && (logado || raiz?.usuario) ? (
              <button type="button" onClick={guardar} disabled={salvar.state !== "idle" || salvar.data?.salvo != null} className="botao-primario text-xs disabled:opacity-60">
                {salvar.data?.salvo != null ? "Salvo" : salvar.state !== "idle" ? "Salvando…" : "Salvar na conta"}
              </button>
            ) : null}
          </div>
        ) : undefined
      }
    >
      {geracao.estado === "erro" && <MensagemConta tom="erro">{geracao.mensagem}</MensagemConta>}
      {geracao.estado === "pronto" && geracao.resultado.parada === "recusa" && (
        <MensagemConta tom="erro">O modelo recusou o pedido.{geracao.resultado.motivoRecusa ? ` ${geracao.resultado.motivoRecusa}` : ""}</MensagemConta>
      )}
      {geracao.estado === "pronto" && geracao.resultado.parada === "limite" && (
        <MensagemConta tom="erro">A resposta atingiu o tamanho máximo e foi cortada. Aumente o tamanho máximo e gere de novo.</MensagemConta>
      )}
      {salvar.data?.erro && <MensagemConta tom="erro">{salvar.data.erro}</MensagemConta>}
      {salvar.data?.salvo != null && (
        <MensagemConta tom="aviso">
          Salvo em{" "}
          <Link to={`/conta/relatorios/${salvar.data.salvo}`} className="link">
            Relatórios salvos
          </Link>
          .
        </MensagemConta>
      )}
      {(texto || geracao.estado === "gerando") && (
        <article className="mt-3" aria-live="polite" aria-busy={geracao.estado === "gerando"}>
          <TextoRelatorio markdown={`${cabecalho(identificacao)}\n\n${texto}${geracao.estado === "gerando" ? " ▍" : ""}`} />
          {geracao.estado === "pronto" && (
            <>
              <TextoRelatorio markdown={apendice(dadosApendice)} />
              {uso && (
                <p className="suave mt-2 text-xs">
                  Respondido por {modeloUsado}; custo aproximado {dolares(custo(dadosModelo(modeloUsado), uso))}.
                </p>
              )}
            </>
          )}
        </article>
      )}
    </Secao>
  );
}

export { ErrorBoundary } from "~/lib/rota";
