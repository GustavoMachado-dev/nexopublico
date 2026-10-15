import { Form } from "react-router";
import type { Route } from "./+types/fornecedor";
import { LinkDeputado } from "~/components/deputado";
import { ErroRota, Vazio } from "~/components/estados";
import { BarrasHorizontais, ColunasMensais } from "~/components/graficos";
import { ExportarCsv, Tabela, type Coluna } from "~/components/tabela";
import { CartaoMetrica, Secao, TituloPagina } from "~/components/ui";
import { buscarFornecedor } from "~/server/gastos.server";
import { anosDisponiveis } from "~/server/referencias.server";
import { categoria, cnpjCpf, moeda, moedaCompacta, numero } from "~/lib/formato";
import { seUrlMudou } from "~/lib/revalidacao";
import type { GastoDeputado } from "~/types/gastos";
import { idDaRota } from "~/lib/url";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = idDaRota(params.id);
  const ano = new URL(request.url).searchParams.get("ano");
  const [fornecedor, anos] = await Promise.all([buscarFornecedor(request, id, ano), anosDisponiveis(request, "despesas")]);
  return { fornecedor, anos };
}

export const shouldRevalidate = seUrlMudou;

/** A API devolve no máximo os 100 deputados que mais pagaram ao fornecedor. */
const LIMITE_DEPUTADOS = 100;

const colunas: Coluna<GastoDeputado>[] = [
  { titulo: "Deputado", principal: true, celula: (g) => <LinkDeputado deputado={g.deputado} />, csv: (g) => g.deputado.nome },
  { titulo: "Partido", celula: () => null, somenteCsv: true, csv: (g) => g.deputado.partido },
  { titulo: "UF", celula: () => null, somenteCsv: true, csv: (g) => g.deputado.uf },
  { titulo: "Lançamentos", alinhar: "direita", celula: (g) => numero(g.lancamentos), csv: (g) => g.lancamentos },
  { titulo: "Total pago", alinhar: "direita", celula: (g) => moeda(g.total), csv: (g) => g.total },
];

export default function FornecedorPagina({ loaderData }: Route.ComponentProps) {
  const { fornecedor: f, anos } = loaderData;

  return (
    <>
      <title>{`${f.nome} — fornecedor da cota — NexoPúblico`}</title>
      <TituloPagina
        sobretitulo="Fornecedor da cota parlamentar"
        titulo={f.nome}
        descricao={`CNPJ/CPF ${cnpjCpf(f.cnpjCpf)}`}
        voltar={{ href: `/fornecedores?ano=${f.ano}`, texto: "Fornecedores" }}
        acoes={
          <Form method="get" className="flex items-center gap-2 text-sm">
            <label htmlFor="ano" className="suave">
              Ano
            </label>
            <select id="ano" name="ano" defaultValue={f.ano} className="campo py-1.5" onChange={(e) => e.currentTarget.form?.requestSubmit()}>
              {anos.map((a) => (
                <option key={a}>{a}</option>
              ))}
            </select>
            <noscript>
              <button className="botao">Ver</button>
            </noscript>
          </Form>
        }
      />

      {f.lancamentos === 0 ? (
        <Secao>
          <Vazio titulo={`Nenhum pagamento em ${f.ano}`} sugestao="Escolha outro ano." />
        </Secao>
      ) : (
        <div className="space-y-6">
          <div className="grid gap-3 sm:grid-cols-3">
            <CartaoMetrica rotulo={`Recebido em ${f.ano}`} valor={moedaCompacta(f.total)} detalhe={moeda(f.total)} metrica="gasto" periodo={String(f.ano)} />
            <CartaoMetrica rotulo="Lançamentos" valor={numero(f.lancamentos)} detalhe={`média de ${moeda(f.total / f.lancamentos)}`} />
            <CartaoMetrica
              rotulo="Deputados que pagaram"
              valor={f.porDeputado.length >= LIMITE_DEPUTADOS ? `${LIMITE_DEPUTADOS}+` : numero(f.porDeputado.length)}
              detalhe={f.porDeputado.length >= LIMITE_DEPUTADOS ? `a lista mostra os ${LIMITE_DEPUTADOS} que mais pagaram` : undefined}
            />
          </div>

          <div className="grid gap-6 lg:grid-cols-2">
            <Secao titulo={`Por mês em ${f.ano}`}>
              <ColunasMensais serie={f.serieMensal} formatar={moeda} formatarEixo={moedaCompacta} />
            </Secao>
            <Secao titulo="Por categoria">
              <BarrasHorizontais
                rotuloLargo
                barras={f.porCategoria.map((c) => ({ chave: c.id, rotulo: categoria(c.nome), valor: c.total, texto: moedaCompacta(c.total) }))}
              />
            </Secao>
          </div>

          <Secao
            titulo="Deputados que pagaram"
            descricao="Do maior para o menor valor no ano."
            acoes={<ExportarCsv itens={f.porDeputado} colunas={colunas} arquivo={`fornecedor-${f.id}-${f.ano}`} />}
          >
            <Tabela itens={f.porDeputado} colunas={colunas} chave={(g) => g.deputado.id} legenda="Deputados que pagaram" />
          </Secao>
        </div>
      )}
    </>
  );
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
