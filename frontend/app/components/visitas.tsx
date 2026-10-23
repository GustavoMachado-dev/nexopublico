import { Link } from "react-router";
import { data, fracao, numero } from "~/lib/formato";
import { tituloPerfil, UFS } from "~/lib/perfil";
import type { GrupoPublico, OrigensVisitas, PeriodoVisitas, Publico, UsoPublico, Visitas } from "~/types/referencias";

/*
 * Contador de visitas. As unidades são definidas onde aparecem: "visita" é um navegador distinto num dia, e num
 * período maior é a soma dos dias (não o número de pessoas distintas, que o método não mede).
 */

const PERIODOS: { chave: keyof Omit<Visitas, "desde" | "origens">; rotulo: string }[] = [
  { chave: "hoje", rotulo: "Hoje" },
  { chave: "semana", rotulo: "Semana corrente" },
  { chave: "mes", rotulo: "Mês corrente" },
  { chave: "ano", rotulo: "Ano corrente" },
  { chave: "total", rotulo: "Total" },
];

/** Uma linha no rodapé. */
export function ResumoVisitas({ visitas }: { visitas: Visitas }) {
  return (
    <Link to="/sobre#visitas" className="hover:underline">
      Visitas hoje: <span className="font-medium tabular-nums">{numero(visitas.hoje.visitas)}</span> · total:{" "}
      <span className="font-medium tabular-nums">{numero(visitas.total.visitas)}</span>
    </Link>
  );
}

/** Quadro completo com método e limitações, na página Sobre. */
export function QuadroVisitas({ visitas }: { visitas: Visitas }) {
  return (
    <div className="space-y-5">
      <table className="w-full max-w-2xl text-sm">
        <caption className="sr-only">Visitas e páginas vistas por período</caption>
        <thead>
          <tr className="suave border-b border-slate-200 text-left dark:border-slate-800">
            <th scope="col" className="py-2 font-medium">Período</th>
            <th scope="col" className="py-2 font-medium">Desde</th>
            <th scope="col" className="py-2 text-right font-medium">Visitas</th>
            <th scope="col" className="py-2 text-right font-medium">Páginas vistas</th>
            <th scope="col" className="py-2 text-right font-medium">Páginas por visita</th>
          </tr>
        </thead>
        <tbody>
          {PERIODOS.map(({ chave, rotulo }) => {
            const p: PeriodoVisitas = visitas[chave];
            return (
              <tr key={chave} className="border-b border-slate-100 last:border-0 dark:border-slate-800/70">
                <th scope="row" className="py-2 text-left font-medium">{rotulo}</th>
                <td className="suave py-2 tabular-nums">{chave === "hoje" ? "—" : data(p.inicio)}</td>
                <td className="py-2 text-right tabular-nums">{numero(p.visitas)}</td>
                <td className="py-2 text-right tabular-nums">{numero(p.paginas)}</td>
                <td className="py-2 text-right tabular-nums">{p.visitas ? (p.paginas / p.visitas).toLocaleString("pt-BR", { maximumFractionDigits: 1 }) : "—"}</td>
              </tr>
            );
          })}
        </tbody>
      </table>

      <div className="grid gap-4 text-sm leading-relaxed md:grid-cols-2">
        <div>
          <h3 className="font-semibold">Definições</h3>
          <dl className="suave mt-1 space-y-1">
            <div>
              <dt className="inline font-medium text-slate-800 dark:text-slate-200">Visita: </dt>
              <dd className="inline">
                um navegador distinto num dia, contado uma vez qualquer que seja o número de páginas abertas. Num período maior que um dia,
                é a soma das visitas diárias: a mesma pessoa em dois dias conta duas vezes. O número de pessoas distintas no período não é
                medido.
              </dd>
            </div>
            <div>
              <dt className="inline font-medium text-slate-800 dark:text-slate-200">Página vista: </dt>
              <dd className="inline">cada página servida pelo servidor do site, inclusive a navegação entre páginas.</dd>
            </div>
            <div>
              <dt className="inline font-medium text-slate-800 dark:text-slate-200">Períodos: </dt>
              <dd className="inline">de calendário, no horário de Brasília; a semana começa na segunda-feira.</dd>
            </div>
          </dl>
        </div>
        <div>
          <h3 className="font-semibold">Método e limitações</h3>
          <ul className="suave mt-1 list-disc space-y-1 pl-5">
            <li>A contagem é feita no servidor, sem cookies; visitas de dias diferentes não são associadas entre si.</li>
            <li>Acessos automatizados conhecidos (robôs de busca e pré-visualização de links) são excluídos.</li>
            <li>
              É uma estimativa: robôs não identificados podem aumentá-la, e vários navegadores numa mesma rede podem ser contados como um
              só.
            </li>
            {visitas.desde && <li>Contagem iniciada em {data(visitas.desde)}.</li>}
          </ul>
        </div>
      </div>
    </div>
  );
}

const ROTULOS_ARQUIVO: Record<string, string> = {
  imagem: "Imagem de prévia",
  sitemap: "Sitemap",
  feed: "Feed",
  download: "Download da base",
};

const ROTULOS_DETALHE: Record<string, string> = {
  whatsapp: "WhatsApp",
  telegram: "Telegram",
  discord: "Discord",
  slack: "Slack",
  linkedin: "LinkedIn",
  x: "X (Twitter)",
  bluesky: "Bluesky",
  facebook: "Facebook",
  google: "Google",
  bing: "Bing",
  outra: "Outra",
  votacoes: "Votações do Plenário",
  deputado: "Deputados",
  tema: "Temas de proposições",
};

function nomeOrigem(origem: string, minimo: number) {
  if (origem === "") return "Direta ou desconhecida";
  if (origem === "*") return `Outras (menos de ${minimo} visitas cada)`;
  return origem;
}

/** Origem das visitas e acessos a arquivos dos últimos 30 dias, com definições e limitações (página Sobre). */
export function QuadroOrigens({ origens: o }: { origens: OrigensVisitas }) {
  // Uma linha por origem, com as visitas em páginas do site e em gráficos incorporados.
  const porOrigem = new Map<string, { pagina: number; incorporado: number }>();
  for (const v of o.visitas) {
    const linha = porOrigem.get(v.origem) ?? { pagina: 0, incorporado: 0 };
    linha[v.tipo] += v.visitas;
    porOrigem.set(v.origem, linha);
  }
  const linhas = [...porOrigem.entries()].sort((a, b) => b[1].pagina + b[1].incorporado - (a[1].pagina + a[1].incorporado));
  const periodo = `${data(o.inicio)} a ${data(o.fim)}`;

  return (
    <div className="space-y-5">
      <div className="grid gap-6 lg:grid-cols-2">
        <table className="w-full text-sm">
          <caption className="mb-2 text-left font-semibold">Origem das visitas, {periodo}</caption>
          <thead>
            <tr className="suave border-b border-slate-200 text-left dark:border-slate-800">
              <th scope="col" className="py-2 font-medium">Origem</th>
              <th scope="col" className="py-2 text-right font-medium">Visitas ao site</th>
              <th scope="col" className="py-2 text-right font-medium">Gráficos incorporados</th>
            </tr>
          </thead>
          <tbody>
            {linhas.length === 0 && (
              <tr>
                <td colSpan={3} className="suave py-2">Nenhuma visita no período.</td>
              </tr>
            )}
            {linhas.map(([origem, n]) => (
              <tr key={origem} className="border-b border-slate-100 last:border-0 dark:border-slate-800/70">
                <th scope="row" className="py-2 text-left font-medium break-all">{nomeOrigem(origem, o.minimoPorOrigem)}</th>
                <td className="py-2 text-right tabular-nums">{numero(n.pagina)}</td>
                <td className="py-2 text-right tabular-nums">{numero(n.incorporado)}</td>
              </tr>
            ))}
          </tbody>
        </table>

        <table className="w-full text-sm">
          <caption className="mb-2 text-left font-semibold">Arquivos que não são páginas, {periodo}</caption>
          <thead>
            <tr className="suave border-b border-slate-200 text-left dark:border-slate-800">
              <th scope="col" className="py-2 font-medium">Arquivo</th>
              <th scope="col" className="py-2 font-medium">Plataforma, feed ou conjunto</th>
              <th scope="col" className="py-2 text-right font-medium">Requisições</th>
            </tr>
          </thead>
          <tbody>
            {o.arquivos.length === 0 && (
              <tr>
                <td colSpan={3} className="suave py-2">Nenhuma requisição no período.</td>
              </tr>
            )}
            {o.arquivos.map((a) => (
              <tr key={`${a.tipo}-${a.detalhe}`} className="border-b border-slate-100 last:border-0 dark:border-slate-800/70">
                <th scope="row" className="py-2 text-left font-medium">{ROTULOS_ARQUIVO[a.tipo] ?? a.tipo}</th>
                <td className="py-2">{ROTULOS_DETALHE[a.detalhe] ?? a.detalhe}</td>
                <td className="py-2 text-right tabular-nums">{numero(a.requisicoes)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="grid gap-4 text-sm leading-relaxed md:grid-cols-2">
        <div>
          <h3 className="font-semibold">Definições</h3>
          <dl className="suave mt-1 space-y-1">
            <div>
              <dt className="inline font-medium text-slate-800 dark:text-slate-200">Origem: </dt>
              <dd className="inline">
                o site indicado pelo cabeçalho Referer na primeira página do dia de cada visita, sem “www.”. Cada visita tem uma origem só.
              </dd>
            </div>
            <div>
              <dt className="inline font-medium text-slate-800 dark:text-slate-200">Gráficos incorporados: </dt>
              <dd className="inline">visitas cuja primeira página do dia foi um gráfico exibido dentro de outro site; a origem é esse site.</dd>
            </div>
            <div>
              <dt className="inline font-medium text-slate-800 dark:text-slate-200">Requisição: </dt>
              <dd className="inline">
                cada pedido de um arquivo. Imagens de prévia e sitemaps são pedidos por robôs de plataformas e buscadores, não por pessoas.
              </dd>
            </div>
          </dl>
        </div>
        <div>
          <h3 className="font-semibold">Limitações</h3>
          <ul className="suave mt-1 list-disc space-y-1 pl-5">
            <li>
              O Referer falta com frequência: aplicativos de mensagem e de e-mail não o enviam, e navegadores e extensões podem suprimi-lo.
              “Direta ou desconhecida” inclui esses casos e não significa que o endereço foi digitado.
            </li>
            <li>O Referer é enviado pelo navegador e pode ser falsificado.</li>
            <li>
              Origens com menos de {o.minimoPorOrigem} visitas no período aparecem somadas em “outras”, para não expor endereços de pouca
              circulação, como a rede interna de uma empresa.
            </li>
            <li>
              Uma plataforma pode buscar a imagem de prévia uma vez e reutilizá-la para todos que veem o link: o número de prévias não é o
              número de pessoas que viram o link.
            </li>
          </ul>
        </div>
      </div>
    </div>
  );
}

const FAIXAS: Record<string, string> = { "18-24": "18 a 24", "25-34": "25 a 34", "35-44": "35 a 44", "45-59": "45 a 59", "60+": "60 ou mais" };

/** Público cadastrado por UF, faixa etária e perfil de uso, com a participação de cada grupo no total. */
const USOS: Record<UsoPublico["acao"], string> = {
  ALERTAS: "recebem alertas por e-mail",
  RELATORIOS: "têm relatórios com IA salvos",
  CHAVES: "têm chave de API ativa",
};

function tabelaPublico(titulo: string, grupos: GrupoPublico[], total: number, nome: (g: string) => string) {
  return (
    <table className="w-full text-sm">
      <caption className="mb-2 text-left font-semibold">{titulo}</caption>
      <tbody>
        {grupos.map((g) => (
          <tr key={g.grupo} className="border-b border-slate-100 last:border-0 dark:border-slate-800/70">
            <th scope="row" className="py-1.5 text-left font-medium">{g.grupo === "OUTROS" ? "Outros" : nome(g.grupo)}</th>
            <td className="py-1.5 text-right tabular-nums">{numero(g.contas)}</td>
            <td className="suave w-16 py-1.5 text-right tabular-nums">{fracao(g.contas / total)}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

function TabelasPublico({ grupos, total }: { grupos: Pick<Publico, "porUf" | "porFaixa" | "porPerfil">; total: number }) {
  return (
    <div className="grid gap-6 lg:grid-cols-3">
      {tabelaPublico("Por UF de residência", grupos.porUf, total, (g) => UFS.find((u) => u.sigla === g)?.nome ?? g)}
      {tabelaPublico("Por faixa etária", grupos.porFaixa, total, (g) => FAIXAS[g] ?? g)}
      {tabelaPublico("Por perfil de uso", grupos.porPerfil, total, tituloPerfil)}
    </div>
  );
}

export function QuadroPublico({ publico: p }: { publico: Publico }) {
  if (p.total == null) return <p className="suave text-sm">Ainda não há contas suficientes para publicar estes totais.</p>;
  const total = p.total;
  const usos = (p.uso ?? []).filter((u) => u.contas != null);
  return (
    <div className="space-y-4">
      <p className="text-sm">
        <span className="font-semibold tabular-nums">{numero(total)}</span> contas com perfil completo.
      </p>
      <TabelasPublico grupos={p} total={total} />
      {usos.length > 0 && (
        <div className="space-y-2 border-t border-slate-200 pt-4 dark:border-slate-800">
          <h3 className="font-semibold">Uso das funcionalidades da conta</h3>
          {usos.map((u) => (
            <details key={u.acao} className="text-sm">
              <summary className="cursor-pointer">
                <span className="font-semibold tabular-nums">{numero(u.contas!)}</span> contas ({fracao(u.contas! / total)}) {USOS[u.acao]}
              </summary>
              <div className="mt-3">
                <TabelasPublico grupos={u} total={u.contas!} />
              </div>
            </details>
          ))}
        </div>
      )}
      <p className="suave text-xs">
        Perfil declarado no cadastro. Uso das funcionalidades na data da consulta, entre as contas com perfil completo; percentuais das
        tabelas de uso sobre as contas que usam a funcionalidade. Grupos com menos de 5 contas são somados em “Outros”, e uma
        funcionalidade usada por menos de 5 contas não aparece.
      </p>
    </div>
  );
}
