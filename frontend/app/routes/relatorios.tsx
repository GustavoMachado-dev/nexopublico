import { useEffect, useMemo, useRef, useState } from "react";
import { Link, useFetcher, useRouteLoaderData } from "react-router";
import type { Route } from "./+types/relatorios";
import type { loader as rootLoader } from "~/root";
import { MensagemConta } from "~/components/conta";
import { MetaPagina } from "~/components/compartilhamento";
import { IconeBaixar, IconeCopiar, IconeExterno, IconeFechar } from "~/components/icones";
import { TextoRelatorio } from "~/components/relatorio";
import { SeletorDeputado } from "~/components/seletor-deputado";
import { Selecao } from "~/components/controles";
import { Secao, TituloPagina } from "~/components/ui";
import { campo, chamarConta, exigirMesmaOrigem, lerFormulario, mensagemDoProblema, tokenDaSessao, usuarioDaRequisicao } from "~/lib/conta.server";
import { config } from "~/lib/config.server";
import { apendice, cabecalho, documento, montarDados, pacoteIa, tokensAproximados, type Recorte } from "~/lib/relatorio/contexto";
import { custo, custoMaximo, dolares, ESFORCOS, modelo as dadosModelo, MODELO_PADRAO, MODELOS, REVISAO_PRECOS, SAIDA_PADRAO, SAIDAS, TETO_ENTRADA, type Esforco } from "~/lib/relatorio/modelos";
import { contarTokens, gerar, listarModelos, type Resultado } from "~/lib/relatorio/provedor";
import { aoProvedor, doProvedor, modeloRegistrado, noProvedor, provedor as dadosProvedor, PROVEDOR_PADRAO, PROVEDORES, type IdProvedor } from "~/lib/relatorio/provedores";
import { lerChave, montarChave, TIPOS_RECORTE, type TipoRecorte } from "~/lib/relatorio/recortes";
import { SISTEMA_RELATORIO, VERSAO_SISTEMA } from "~/lib/relatorio/sistema";
import { useReferencias } from "~/lib/use-referencias";
import { anosDisponiveis } from "~/server/referencias.server";

/*
 * Relatórios com IA usando a chave de API do próprio usuário, no provedor que ele escolher (docs/spec-contas-ia-infra.md,
 * C4 e 6.9). Exige JavaScript: a chamada ao modelo sai do navegador, direto para o provedor, e a chave não passa pelo
 * NexoPúblico. Só esta página tem os provedores no connect-src da CSP (Caddyfile); por isso os links para cá recarregam o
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

/** Uma chave e um modelo guardados por provedor; o provedor escolhido por último também. */
const chaveArmazenada = (id: IdProvedor) => `nexo:chave-${id}`;
const modeloArmazenado = (id: IdProvedor) => `nexo:modelo-${id}`;
const PROVEDOR_ARMAZENADO = "nexo:provedor";

function lerLocal(nome: string): string | null {
  try {
    return localStorage.getItem(nome);
  } catch {
    return null;
  }
}

function gravarLocal(nome: string, valor: string) {
  try {
    if (valor) localStorage.setItem(nome, valor);
    else localStorage.removeItem(nome);
  } catch {
    // Armazenamento bloqueado: vale só para esta página.
  }
}

/*
 * Sugestões de pedido, em grupos, como ponto de partida para interpretar os dados. Todas pedem descrição e
 * contexto, nunca avaliação (o prompt de sistema já proíbe julgar pessoas, partidos ou condutas); cada uma cabe a um
 * ou mais tipos de recorte. Clicar numa substitui o texto do pedido.
 */
const PEDIDOS_PRONTOS: readonly { grupo: string; itens: readonly string[] }[] = [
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
 * Dois modos de uso. "levar": o conjunto (instruções, dados e pedido) é montado aqui e copiado ou baixado, para colar
 * no chat de IA que a pessoa já usa — sem chave de API. "gerar": a chamada ao modelo sai do navegador com a chave do
 * próprio usuário (o fluxo original). O modo fica guardado para a próxima visita.
 */
type Modo = "levar" | "gerar";
const MODO_ARMAZENADO = "nexo:relatorio-modo";

/** Interfaces de chat onde o conjunto pode ser colado. Abrir é uma navegação comum; nenhum dado sai daqui. */
const CHATS_IA: readonly { nome: string; url: string }[] = [
  { nome: "ChatGPT", url: "https://chatgpt.com/" },
  { nome: "Claude", url: "https://claude.ai/new" },
  { nome: "Gemini", url: "https://gemini.google.com/app" },
  { nome: "Le Chat", url: "https://chat.mistral.ai/chat" },
  { nome: "Grok", url: "https://grok.com/" },
  { nome: "DeepSeek", url: "https://chat.deepseek.com/" },
];

type Geracao =
  | { estado: "ocioso" }
  | { estado: "gerando"; texto: string; inicio: string }
  | { estado: "pronto"; resultado: Resultado; inicio: string }
  | { estado: "erro"; mensagem: string; texto?: string };

function lerChaveGuardada(id: IdProvedor): { chave: string; lembrar: boolean } {
  try {
    const local = localStorage.getItem(chaveArmazenada(id));
    if (local) return { chave: local, lembrar: true };
    return { chave: sessionStorage.getItem(chaveArmazenada(id)) ?? "", lembrar: false };
  } catch {
    return { chave: "", lembrar: false };
  }
}

function guardarChave(id: IdProvedor, chave: string, lembrar: boolean) {
  try {
    localStorage.removeItem(chaveArmazenada(id));
    sessionStorage.removeItem(chaveArmazenada(id));
    if (chave) (lembrar ? localStorage : sessionStorage).setItem(chaveArmazenada(id), chave);
  } catch {
    // Armazenamento bloqueado: a chave fica só na memória desta página.
  }
}

export default function Relatorios({ loaderData }: Route.ComponentProps) {
  const { iniciais, anos, logado, contas, site } = loaderData;
  const [hidratado, setHidratado] = useState(false);
  const [modo, setModo] = useState<Modo>("levar");
  const [provedorId, setProvedorId] = useState<IdProvedor>(PROVEDOR_PADRAO);
  const [modeloLivre, setModeloLivre] = useState("");
  const [listaModelos, setListaModelos] = useState<{ provedor: IdProvedor; modelos: string[] } | null>(null);
  const [listando, setListando] = useState(false);
  const [erroLista, setErroLista] = useState<string | null>(null);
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
    const salvo = lerLocal(PROVEDOR_ARMAZENADO);
    const id = PROVEDORES.some((p) => p.id === salvo) ? (salvo as IdProvedor) : PROVEDOR_PADRAO;
    trocarProvedor(id);
    if (lerLocal(MODO_ARMAZENADO) === "gerar") setModo("gerar");
    setHidratado(true);
    iniciais.forEach((c) => adicionar(c));
    // Só ao abrir a página.
  }, []);

  /** Troca de modo: fica guardado para a próxima visita (vazio no padrão, para não poluir o armazenamento). */
  function trocarModo(m: Modo) {
    setModo(m);
    gravarLocal(MODO_ARMAZENADO, m === "levar" ? "" : m);
  }

  useEffect(() => {
    if (hidratado) guardarChave(provedorId, chave.trim(), lembrar);
  }, [chave, lembrar, hidratado]);

  useEffect(() => {
    if (hidratado && provedorId !== "anthropic") gravarLocal(modeloArmazenado(provedorId), modeloLivre.trim());
  }, [modeloLivre, hidratado]);

  /** Troca de provedor: cada um tem a própria chave e o próprio modelo guardados. */
  function trocarProvedor(id: IdProvedor) {
    const g = lerChaveGuardada(id);
    setProvedorId(id);
    setChave(g.chave);
    setLembrar(g.lembrar);
    setMostrarChave(false);
    setModeloLivre(lerLocal(modeloArmazenado(id)) ?? "");
    setErroLista(null);
    setContagem(null);
    gravarLocal(PROVEDOR_ARMAZENADO, id === PROVEDOR_PADRAO ? "" : id);
  }

  async function carregarModelos() {
    setListando(true);
    setErroLista(null);
    try {
      const modelos = await listarModelos(provedorId, chave.trim());
      setListaModelos({ provedor: provedorId, modelos });
      if (modelos.length === 0) setErroLista("O provedor não informou a lista. Digite o nome do modelo.");
    } catch (e) {
      setErroLista((e as Error).message);
    } finally {
      setListando(false);
    }
  }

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
  const pacote = useMemo(() => pacoteIa(SISTEMA_RELATORIO, recortes, pedido), [recortes, pedido]);
  const m = dadosModelo(modeloId);
  const pv = dadosProvedor(provedorId);
  const claude = provedorId === "anthropic";
  const modeloEscolhido = claude ? modeloId : modeloLivre.trim();
  const pedidoProvedor = { provedor: provedorId, chave: chave.trim(), modelo: modeloEscolhido, esforco, maxTokens, dados, pedido: pedido.trim() };
  const baseContagem = `${provedorId}|${modeloEscolhido}|${dados}|${pedido.trim()}`;
  const contagemAtual = contagem?.base === baseContagem ? contagem.tokens : null;
  const aproximado = tokensAproximados(dados + pedido);
  const acimaDoTeto = (contagemAtual ?? aproximado) > TETO_ENTRADA;
  const gerando = geracao.estado === "gerando";
  const podeEnviar = hidratado && !!chave.trim() && !!modeloEscolhido && recortes.length > 0 && !!pedido.trim() && !gerando && !acimaDoTeto;

  async function estimar() {
    setContando(true);
    try {
      const tokens = await contarTokens(pedidoProvedor);
      if (tokens != null) setContagem({ tokens, base: baseContagem });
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
      const contados = contagemAtual ?? (await contarTokens(pedidoProvedor));
      if (contados != null) setContagem({ tokens: contados, base: baseContagem });
      const tokens = contados ?? aproximado;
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
      <MetaPagina titulo="Relatórios com IA" descricao="Reúna dados abertos da Câmara organizados pelo NexoPúblico e um pedido, e leve o conjunto para a IA da sua preferência: copie para colar em qualquer chat ou gere aqui com a sua chave de API." />
      <TituloPagina
        titulo="Relatórios com IA"
        descricao="Escolha os dados, descreva o relatório e leve o conjunto para a IA da sua preferência. Copie o texto pronto para colar em qualquer chat (ChatGPT, Claude, Gemini e outros), sem chave, ou gere o relatório aqui mesmo com a sua chave de API."
        acoes={
          logado ? (
            <Link to="/conta/relatorios" className="botao">
              Relatórios salvos
            </Link>
          ) : undefined
        }
      />
      <noscript>
        <MensagemConta tom="erro">Esta página precisa de JavaScript: o conjunto é montado e o texto é gerado no seu navegador.</MensagemConta>
      </noscript>

      <SeletorModo modo={modo} aoMudar={trocarModo} />

      <div className="mt-6 grid gap-6 xl:grid-cols-[minmax(0,3fr)_minmax(0,1fr)]">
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
            <p className="suave mt-3 text-xs">Sugestões para interpretar os dados — clique para usar como ponto de partida:</p>
            <div className="mt-2 flex flex-col gap-3">
              {PEDIDOS_PRONTOS.map((g) => (
                <div key={g.grupo}>
                  <div className="rotulo mb-1.5">{g.grupo}</div>
                  <div className="flex flex-wrap gap-1.5">
                    {g.itens.map((p) => (
                      <button key={p} type="button" onClick={() => setPedido(p)} className="chip text-left text-xs">
                        {p}
                      </button>
                    ))}
                  </div>
                </div>
              ))}
            </div>
          </Secao>

          {modo === "gerar" && (
            <Resultado
              geracao={geracao}
              provedorId={provedorId}
              modeloId={modeloEscolhido}
              esforco={claude ? esforco : null}
              pedido={pedido.trim()}
              recortes={recortes}
              site={site}
              logado={logado}
              contas={contas}
              aoCancelar={() => cancelar.current?.abort()}
            />
          )}
        </div>

        <aside className="flex flex-col gap-6">
          {modo === "levar" ? (
            <PainelLevar pacote={pacote} temDados={recortes.length > 0} temPedido={!!pedido.trim()} />
          ) : (
          <>
          <Secao titulo="Provedor e chave">
            <div className="flex flex-col gap-2 text-sm">
              <Selecao
                rotulo="Provedor"
                todos={null}
                valor={provedorId}
                aoMudar={(v) => trocarProvedor(v as IdProvedor)}
                opcoes={PROVEDORES.map((x) => ({ valor: x.id, texto: x.nome, detalhe: x.nome === x.empresa ? undefined : x.empresa }))}
              />
              <label htmlFor="chave" className="mt-1 font-medium">
                Chave de API
              </label>
              <div className="flex gap-1.5">
                <input
                  id="chave"
                  type={mostrarChave ? "text" : "password"}
                  autoComplete="off"
                  spellCheck={false}
                  value={chave}
                  onChange={(e) => setChave(e.target.value)}
                  placeholder={pv.exemploChave}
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
                A chave fica só no seu navegador e é enviada apenas {aoProvedor(pv)}.
                {lembrar
                  ? " Guardada neste navegador: extensões e quem usar este computador podem lê-la."
                  : " Ela é apagada ao fechar a aba."}
              </p>
              {chave && (
                <button type="button" onClick={() => { setChave(""); setLembrar(false); }} className="link self-start text-xs">
                  Apagar a chave deste navegador
                </button>
              )}
              <a href={pv.chaves} target="_blank" rel="noopener noreferrer" className="link text-xs">
                Criar uma chave {noProvedor(pv)}
              </a>
            </div>
          </Secao>

          <Secao titulo="3. Modelo">
            <div className="flex flex-col gap-3 text-sm">
              {claude ? (
                <>
                  <Selecao
                    rotulo="Modelo"
                    todos={null}
                    valor={modeloId}
                    aoMudar={setModeloId}
                    opcoes={MODELOS.map((x) => ({ valor: x.id, texto: x.nome, detalhe: x.uso }))}
                  />
                  <Selecao
                    rotulo="Esforço"
                    todos={null}
                    valor={esforco}
                    aoMudar={(v) => setEsforco(v as Esforco)}
                    opcoes={ESFORCOS.map((x) => ({ valor: x.valor, texto: x.titulo }))}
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
                    value={modeloLivre}
                    onChange={(e) => setModeloLivre(e.target.value)}
                    placeholder="Nome do modelo"
                    className="campo w-full font-mono text-xs"
                  />
                  <datalist id="modelos-provedor">
                    {listaModelos?.provedor === provedorId && listaModelos.modelos.map((x) => <option key={x} value={x} />)}
                  </datalist>
                  <button type="button" onClick={carregarModelos} disabled={!chave.trim() || listando} className="link self-start text-xs disabled:opacity-60">
                    {listando
                      ? "Carregando os modelos…"
                      : listaModelos?.provedor === provedorId && listaModelos.modelos.length
                        ? `${listaModelos.modelos.length} modelos disponíveis na sua conta`
                        : "Ver os modelos disponíveis na sua conta"}
                  </button>
                  {erroLista && <p className="text-xs text-red-700 dark:text-red-300">{erroLista}</p>}
                </div>
              )}
              <Selecao
                rotulo="Tamanho máximo da resposta"
                todos={null}
                valor={String(maxTokens)}
                aoMudar={(v) => setMaxTokens(Number(v))}
                opcoes={SAIDAS.map((x) => ({ valor: String(x), texto: `${x.toLocaleString("pt-BR")} tokens` }))}
              />
              {claude && <p className="suave text-xs">Mais esforço tende a produzir respostas mais cuidadosas e consome mais tokens de saída.</p>}

              <div className="rounded-lg bg-slate-100 p-3 text-xs dark:bg-slate-800">
                <div className="flex justify-between gap-2">
                  <span>Entrada</span>
                  <span className="tabular-nums">
                    {contagemAtual != null ? `${contagemAtual.toLocaleString("pt-BR")} tokens` : `cerca de ${aproximado.toLocaleString("pt-BR")} tokens`}
                  </span>
                </div>
                {claude ? (
                  <>
                    <div className="mt-1 flex justify-between gap-2">
                      <span>Custo máximo</span>
                      <span className="tabular-nums">{dolares(custoMaximo(m, contagemAtual ?? aproximado, maxTokens))}</span>
                    </div>
                    <p className="suave mt-2">
                      US$ {m.entrada.toLocaleString("pt-BR")} por milhão de tokens de entrada e US$ {m.saida.toLocaleString("pt-BR")} de saída
                      {m.acima && ` (até ${m.acima.faixa.toLocaleString("pt-BR")} tokens de entrada)`}; preços de {REVISAO_PRECOS.split("-").reverse().join("/")}. A
                      cobrança é feita pela Anthropic, na sua conta.
                    </p>
                  </>
                ) : (
                  <p className="suave mt-2">O custo segue a tabela de preços {doProvedor(pv)} para o modelo escolhido e é cobrado na sua conta.</p>
                )}
                {acimaDoTeto && <p className="mt-2 font-medium text-red-700 dark:text-red-300">Dados grandes demais para um relatório. Remova algum recorte.</p>}
              </div>

              <div className="flex flex-wrap gap-2">
                {claude && (
                  <button type="button" onClick={estimar} disabled={!chave.trim() || recortes.length === 0 || contando || gerando} className="botao disabled:opacity-60">
                    {contando ? "Contando…" : "Contar tokens"}
                  </button>
                )}
                <button type="button" onClick={enviar} disabled={!podeEnviar} className="botao-primario disabled:opacity-60">
                  {gerando ? "Gerando…" : "Gerar relatório"}
                </button>
              </div>
              {hidratado && !chave.trim() && <p className="suave text-xs">Informe a chave de API para gerar.</p>}
              {hidratado && chave.trim() && !modeloEscolhido && <p className="suave text-xs">Informe o modelo para gerar.</p>}
            </div>
          </Secao>
          </>
          )}
        </aside>
      </div>
    </>
  );
}

/**
 * Escolha entre os dois modos de uso, com uma linha explicando o que cada um faz. Um grupo de rádio (radiogroup) com
 * dois segmentos no trilho do design; só com JavaScript, como o resto da página.
 */
function SeletorModo({ modo, aoMudar }: { modo: Modo; aoMudar: (m: Modo) => void }) {
  const opcoes: { valor: Modo; titulo: string; detalhe: string }[] = [
    { valor: "levar", titulo: "Levar para outra IA", detalhe: "Copie ou baixe o conjunto pronto e cole no chat de IA que você já usa. Não precisa de chave de API." },
    { valor: "gerar", titulo: "Gerar aqui", detalhe: "Gere o relatório nesta página com a sua própria chave de API, no provedor que escolher." },
  ];
  const atual = opcoes.find((o) => o.valor === modo)!;
  return (
    <Secao titulo="Como você quer usar os dados?">
      <div role="radiogroup" aria-label="Como você quer usar os dados?" className="trilho-segmentos max-w-lg">
        {opcoes.map((o) => (
          <label key={o.valor} className="segmento">
            <input type="radio" name="modo-relatorio" className="sr-only" checked={modo === o.valor} onChange={() => aoMudar(o.valor)} />
            {o.titulo}
          </label>
        ))}
      </div>
      <p className="suave mt-3 text-sm text-pretty">{atual.detalhe}</p>
    </Secao>
  );
}

/**
 * Modo "Levar para outra IA": o conjunto (instruções, dados e pedido) pronto para copiar, baixar ou colar num chat.
 * Não chama nenhum provedor nem usa chave; o que acontece com os dados depois é do serviço que a pessoa escolher.
 */
function PainelLevar({ pacote, temDados, temPedido }: { pacote: string; temDados: boolean; temPedido: boolean }) {
  const [copiado, setCopiado] = useState(false);

  async function copiar(): Promise<boolean> {
    try {
      await navigator.clipboard.writeText(pacote);
      setCopiado(true);
      setTimeout(() => setCopiado(false), 2500);
      return true;
    } catch {
      return false;
    }
  }

  function baixar() {
    const url = URL.createObjectURL(new Blob([pacote], { type: "text/markdown;charset=utf-8" }));
    const a = document.createElement("a");
    a.href = url;
    a.download = `dados-nexopublico-${new Date().toISOString().slice(0, 10)}.md`;
    a.click();
    URL.revokeObjectURL(url);
  }

  const tokens = tokensAproximados(pacote);

  return (
    <Secao titulo="Conjunto para enviar">
      {!temDados ? (
        <p className="suave text-sm">Escolha ao menos um conjunto de dados em “1. Dados” para montar o texto.</p>
      ) : (
        <div className="flex flex-col gap-3 text-sm">
          <p className="suave">
            Instruções do NexoPúblico, os dados escolhidos e o seu pedido, num texto só. Copie e cole no chat da IA que
            preferir.
          </p>

          <div className="flex flex-wrap gap-2">
            <button type="button" onClick={copiar} className="botao-primario">
              <IconeCopiar /> {copiado ? "Copiado" : "Copiar conjunto"}
            </button>
            <button type="button" onClick={baixar} className="botao">
              <IconeBaixar /> Baixar .md
            </button>
          </div>

          <div>
            <div className="rotulo mb-1.5">Abrir um chat e colar</div>
            <div className="flex flex-wrap gap-1.5">
              {CHATS_IA.map((c) => (
                <a key={c.nome} href={c.url} target="_blank" rel="noopener noreferrer" onClick={() => copiar()} className="chip" title={`Copiar o conjunto e abrir o ${c.nome} em outra aba`}>
                  {c.nome} <IconeExterno className="size-3" />
                </a>
              ))}
            </div>
            <p className="suave mt-1.5 text-xs">Ao abrir, o conjunto já fica copiado: cole no chat com Ctrl + V (⌘ + V no Mac).</p>
          </div>

          {!temPedido && <p className="suave text-xs">Sem um pedido, o conjunto leva um lembrete no lugar; você pode descrever o relatório aqui ou direto no chat.</p>}

          <div className="rounded-lg bg-slate-100 p-3 text-xs dark:bg-slate-800">
            <div className="flex justify-between gap-2">
              <span>Tamanho aproximado</span>
              <span className="tabular-nums">cerca de {tokens.toLocaleString("pt-BR")} tokens</span>
            </div>
            <p className="suave mt-2">Modelos de chat têm um limite próprio de texto por mensagem; conjuntos muito grandes podem precisar de menos dados.</p>
          </div>

          <details>
            <summary className="link cursor-pointer text-xs">Ver o texto que será copiado</summary>
            <pre className="mt-2 max-h-80 overflow-auto rounded bg-slate-100 p-2 text-[11px] whitespace-pre-wrap dark:bg-slate-800">{pacote}</pre>
          </details>
        </div>
      )}
    </Secao>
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
        <Selecao
          rotulo="Tipo"
          todos={null}
          valor={tipo}
          aoMudar={(v) => {
            setTipo(v as TipoRecorte);
            setAlvo("");
            setIds([]);
          }}
          opcoes={TIPOS_RECORTE.map((t) => ({ valor: t.tipo, texto: t.titulo }))}
        />
        {def.ano && (
          <Selecao
            rotulo="Ano"
            todos={null}
            valor={ano != null ? String(ano) : ""}
            aoMudar={(v) => setAno(Number(v))}
            opcoes={anos.map((a) => ({ valor: String(a), texto: String(a) }))}
            colunas={4}
          />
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
          <Selecao
            rotulo="Partido"
            rotuloVisivel={false}
            todos="Escolha o partido"
            valor={alvo}
            aoMudar={setAlvo}
            opcoes={refs.partidos.map((p) => ({ valor: String(p.id), texto: p.sigla ?? p.nome }))}
          />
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
  provedorId,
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
  provedorId: IdProvedor;
  modeloId: string;
  esforco: Esforco | null;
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
  const identificacao = { modelo: modeloUsado, esforco, data: inicio, provedor: provedorId };
  const dadosApendice = { pedido, versaoSistema: VERSAO_SISTEMA, recortes, uso, modeloId: modeloUsado, site, provedor: provedorId };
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
      modelo: modeloRegistrado(provedorId, modeloUsado),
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
              {uso && provedorId === "anthropic" && (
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
