import { Form, useRouteLoaderData, useSearchParams } from "react-router";
import type { Route } from "./+types/sessoes";
import type { loader as contaLoader } from "./layout";
import { BotaoEnviar, EscolhaTamanhoTexto, MensagemConta } from "~/components/conta";
import { MetaPagina } from "~/components/compartilhamento";
import { Secao, Selo } from "~/components/ui";
import { campo, lerFormulario, chamarConta, exigirMesmaOrigem, exigirUsuario, mensagemDoProblema } from "~/lib/conta.server";
import { instante } from "~/lib/formato";
import { tituloPerfil } from "~/lib/perfil";
import type { SessaoListada } from "~/types/conta";

export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await exigirUsuario(request);
  const r = await chamarConta<SessaoListada[]>("/sessoes", { sessao: token });
  return { sessoes: r.ok ? r.dados : null };
}

export async function action({ request }: Route.ActionArgs) {
  exigirMesmaOrigem(request);
  const { token } = await exigirUsuario(request);
  const f = await lerFormulario(request);
  const r = await chamarConta("/sessoes/encerrar", { sessao: token, id: campo(f, "id") });
  return r.ok ? { aviso: "Dispositivo desconectado." } : { erro: mensagemDoProblema(r.problema) };
}

export default function Sessoes({ loaderData, actionData }: Route.ComponentProps) {
  const usuario = useRouteLoaderData<typeof contaLoader>("routes/conta/layout")?.usuario;
  const [busca] = useSearchParams();
  const { sessoes } = loaderData;
  return (
    <>
      <MetaPagina titulo="Minha conta" indexar={false} />
      {busca.get("aviso") === "bem-vindo" && !actionData && <MensagemConta tom="aviso">Conta criada.</MensagemConta>}
      {actionData?.aviso && <MensagemConta tom="aviso">{actionData.aviso}</MensagemConta>}
      {actionData?.erro && <MensagemConta tom="erro">{actionData.erro}</MensagemConta>}

      <div className="grid gap-6 xl:grid-cols-2">
        <Secao titulo="Conta">
          <dl className="grid gap-3 text-sm sm:grid-cols-2">
            <div>
              <dt className="rotulo">E-mail</dt>
              <dd className="mt-0.5 break-all">{usuario?.email}</dd>
            </div>
            <div>
              <dt className="rotulo">Criada em</dt>
              <dd className="mt-0.5 tabular-nums">{instante(usuario?.criadoEm)}</dd>
            </div>
            {usuario?.perfil && (
              <>
                <div>
                  <dt className="rotulo">Nome</dt>
                  <dd className="mt-0.5">{usuario.perfil.nome}</dd>
                </div>
                <div>
                  <dt className="rotulo">UF e perfil</dt>
                  <dd className="mt-0.5">
                    {usuario.perfil.uf} · {tituloPerfil(usuario.perfil.perfil)}
                  </dd>
                </div>
              </>
            )}
          </dl>
        </Secao>

        <Secao titulo="Acessibilidade">
          <EscolhaTamanhoTexto />
        </Secao>
      </div>

      <Secao
        titulo="Dispositivos conectados"
        acoes={
          <Form method="post" action="/sair">
            <input type="hidden" name="todas" value="sim" />
            <BotaoEnviar perigo>Sair de todos</BotaoEnviar>
          </Form>
        }
      >
        {sessoes == null ? (
          <MensagemConta tom="erro">Não foi possível listar as sessões agora. Tente de novo em instantes.</MensagemConta>
        ) : (
          <ul className="divide-y divide-slate-200 dark:divide-slate-700">
            {sessoes.map((s) => (
              <li key={s.id} className="flex flex-wrap items-center justify-between gap-3 py-3 first:pt-0 last:pb-0">
                <div className="min-w-0 text-sm">
                  <div className="flex items-center gap-2 font-medium">
                    {s.descricao ?? "Navegador não identificado"}
                    {s.atual && <Selo tom="destaque">Este dispositivo</Selo>}
                  </div>
                  <div className="suave mt-0.5 text-xs tabular-nums">
                    Conectado desde {instante(s.criadaEm)}
                  </div>
                </div>
                {s.atual ? (
                  <Form method="post" action="/sair">
                    <BotaoEnviar perigo>Sair</BotaoEnviar>
                  </Form>
                ) : (
                  <Form method="post">
                    <input type="hidden" name="id" value={s.id} />
                    <BotaoEnviar perigo>Desconectar</BotaoEnviar>
                  </Form>
                )}
              </li>
            ))}
          </ul>
        )}
      </Secao>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
