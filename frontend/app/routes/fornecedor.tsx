import type { Route } from "./+types/fornecedor";
import { LinkDeputado } from "~/components/deputado";
import { Vazio } from "~/components/estados";
import { BarrasHorizontais, ColunasMensais } from "~/components/graficos";
import { ExportarCsv, Tabela, type Coluna } from "~/components/tabela";
import { CartaoMetrica, Secao, TituloPagina } from "~/components/ui";
import { FiltroRapido, opcoesAnos } from "~/components/filtros";
import { buscarFornecedor } from "~/server/gastos.server";
import { anosDisponiveis } from "~/server/referencias.server";
import { comCache } from "~/lib/cache-cliente";
import { categoria, cnpjCpf, ehCpf, moeda, moedaCompacta, numero } from "~/lib/formato";
import type { GastoDeputado } from "~/types/gastos";
import { idDaRota } from "~/lib/url";
import { imagemPrevia, MetaPagina } from "~/components/compartilhamento";
import { descricaoPrevia, previaFornecedor } from "~/lib/compartilhamento";
import { ComoCitar } from "~/components/citacao";
import { FONTES } from "~/lib/citacao";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = idDaRota(params.id);
  const ano = new URL(request.url).searchParams.get("ano");
  const [fornecedor, anos] = await Promise.all([buscarFornecedor(request, id, ano), anosDisponiveis("despesas")]);
  return { fornecedor, anos };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("fornecedor", args);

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
  const previa = previaFornecedor(f);

  return (
    <>
      <MetaPagina
        titulo={`${f.nome} — fornecedor da cota`}
        indexar={!ehCpf(f.cnpjCpf)}
        descricao={descricaoPrevia(previa)}
        imagem={imagemPrevia("fornecedores", f.id, previa, { ano: f.ano })}
      />
      <TituloPagina
        sobretitulo="Fornecedor da cota parlamentar"
        titulo={f.nome}
        descricao={`CNPJ/CPF ${cnpjCpf(f.cnpjCpf)}`}
        voltar={{ href: `/fornecedores?ano=${f.ano}`, texto: "Fornecedores" }}
        acoes={
          <FiltroRapido
            nome="ano"
            rotulo="Ano"
            valor={String(f.ano)}
            opcoes={opcoesAnos(anos)}
            colunas={4}
          />
        }
      />

      {f.lancamentos === 0 ? (
        <Secao>
          <Vazio titulo={`Nenhum pagamento em ${f.ano}`} sugestao="Escolha outro ano." />
        </Secao>
      ) : (
        <div className="space-y-6">
          <div className="grade-12">
            <CartaoMetrica className="s3" rotulo={`Recebido em ${f.ano}`} valor={moedaCompacta(f.total)} detalhe={moeda(f.total)} metrica="gasto" periodo={String(f.ano)} />
            <CartaoMetrica className="s3" rotulo="Lançamentos" valor={numero(f.lancamentos)} detalhe={`média de ${moeda(f.total / f.lancamentos)}`} />
            <CartaoMetrica
              className="s6"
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
      <ComoCitar titulo={`${f.nome} — fornecedor da cota em ${f.ano}`} recursos={[...FONTES.deputados, ...FONTES.despesas]} anos={[f.ano]} efetivos={{ ano: f.ano }} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
