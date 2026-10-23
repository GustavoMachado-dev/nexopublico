import type { Route } from "./+types/frente";
import { LinkDeputado } from "~/components/deputado";
import { BarrasHorizontais } from "~/components/graficos";
import { IconeDocumento, IconeExterno } from "~/components/icones";
import { CartaoMetrica, Secao, Selo, TextoRecolhivel, TituloPagina } from "~/components/ui";
import { buscarFrente } from "~/server/frentes.server";
import { comCache } from "~/lib/cache-cliente";
import { data, nomeDeputado, numero, partidoUf } from "~/lib/formato";
import { idDaRota, linkExterno } from "~/lib/url";
import { imagemPrevia, MetaPagina } from "~/components/compartilhamento";
import { descricaoPrevia, previaFrente } from "~/lib/compartilhamento";
import { ComoCitar } from "~/components/citacao";
import { FONTES } from "~/lib/citacao";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = idDaRota(params.id);
  return { frente: await buscarFrente(request, id) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("frente", args);

export default function FrentePagina({ loaderData }: Route.ComponentProps) {
  const { frente: f } = loaderData;
  const previa = previaFrente(f);
  const membros = [...f.membros].sort(
    (a, b) =>
      Number(/membro/i.test(a.cargo ?? "membro")) - Number(/membro/i.test(b.cargo ?? "membro")) ||
      nomeDeputado(a.deputado).localeCompare(nomeDeputado(b.deputado)),
  );

  return (
    <>
      <MetaPagina titulo={f.titulo} descricao={descricaoPrevia(previa)} imagem={imagemPrevia("frentes", f.id, previa)} />
      <TituloPagina
        sobretitulo={`Frente parlamentar · ${f.legislatura}ª legislatura`}
        titulo={f.titulo}
        voltar={{ href: "/frentes", texto: "Frentes parlamentares" }}
        acoes={
          linkExterno(f.urlDocumento) ? (
            <a href={linkExterno(f.urlDocumento)} target="_blank" rel="noreferrer" className="botao">
              <IconeDocumento /> Documento de criação <IconeExterno className="size-3" />
            </a>
          ) : undefined
        }
      />

      <div className="space-y-6">
        <div className="grade-12">
          <CartaoMetrica className="s3" rotulo="Deputados membros" valor={numero(f.membros.length)} />
          <CartaoMetrica
            className="s3"
            rotulo="Coordenação"
            valor={<span className="text-lg">{f.coordenador ? nomeDeputado(f.coordenador) : "—"}</span>}
            detalhe={f.coordenador ? partidoUf(f.coordenador) : undefined}
          />
          <CartaoMetrica className="s6" rotulo="Criação" valor={<span className="text-lg">{data(f.criacao)}</span>} detalhe={f.telefone ? `Telefone ${f.telefone}` : undefined} />
        </div>

        <div className="grid gap-6 xl:grid-cols-[1fr_3fr]">
          <Secao titulo="Membros por partido" descricao="Partido atual de cada deputado.">
            <BarrasHorizontais
              cor="bg-slate-500/70 dark:bg-slate-400/60"
              barras={f.porPartido.map((p) => ({ chave: p.partido, rotulo: p.partido, valor: p.membros, texto: numero(p.membros) }))}
            />
          </Secao>

          <Secao titulo="Membros">
            <ul className="grid max-h-[40rem] gap-x-6 gap-y-1.5 overflow-y-auto text-sm sm:grid-cols-2">
              {membros.map((m) => (
                <li key={m.deputado.id} className="flex items-center justify-between gap-2">
                  <LinkDeputado deputado={m.deputado} />
                  {m.cargo && !/membro/i.test(m.cargo) && <Selo tom="destaque">{m.cargo}</Selo>}
                </li>
              ))}
            </ul>
          </Secao>
        </div>

        {f.situacao && (
          <Secao titulo="Histórico do registro" descricao="Como publicado pela Câmara.">
            <TextoRecolhivel texto={f.situacao} linhas={3} />
          </Secao>
        )}
      </div>
      <ComoCitar titulo={f.titulo} recursos={FONTES.frentes} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
