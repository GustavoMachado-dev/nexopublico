import { Form, useRouteLoaderData } from "react-router";
import type { Route } from "./+types/perfil";
import type { loader as contaLoader } from "./layout";
import { BotaoEnviar, CamposPerfil, MensagemConta } from "~/components/conta";
import { MetaPagina } from "~/components/compartilhamento";
import { Secao } from "~/components/ui";
import { chamarConta, erroDoProblema, exigirMesmaOrigem, exigirUsuario, lerFormulario, perfilDoFormulario, type ErroFormulario } from "~/lib/conta.server";
import type { PerfilConta } from "~/types/conta";

type Resposta = { aviso?: string; perfil?: Partial<PerfilConta> } & Partial<ErroFormulario>;

export async function loader({ request }: Route.LoaderArgs) {
  await exigirUsuario(request);
  return null;
}

export async function action({ request }: Route.ActionArgs): Promise<Resposta> {
  exigirMesmaOrigem(request);
  const { token } = await exigirUsuario(request);
  const perfil = perfilDoFormulario(await lerFormulario(request));
  const r = await chamarConta("/perfil", { sessao: token, ...perfil });
  return r.ok ? { aviso: "Perfil atualizado." } : { ...erroDoProblema(r.problema), perfil: { ...perfil, nascimento: perfil.nascimento ?? undefined } };
}

export default function Perfil({ actionData }: Route.ComponentProps) {
  const usuario = useRouteLoaderData<typeof contaLoader>("routes/conta/layout")?.usuario;
  const r = actionData as Resposta | undefined;
  const erros: Record<string, string> = r?.campo && r.erro ? { [r.campo]: r.erro } : {};
  return (
    <>
      <MetaPagina titulo="Perfil" indexar={false} />
      {r?.aviso && <MensagemConta tom="aviso">{r.aviso}</MensagemConta>}
      {r?.erro && !r.campo && <MensagemConta tom="erro">{r.erro}</MensagemConta>}
      <Secao
        titulo="Perfil"
        descricao="Usado em métricas agregadas de quem consulta os dados (por UF, faixa etária e perfil), publicadas só em totais. Nenhum destes dados aparece para outras pessoas."
      >
        {/* key: depois de salvar, os campos voltam aos valores gravados. */}
        <Form method="post" className="flex max-w-2xl flex-col gap-5" key={JSON.stringify(usuario?.perfil)}>
          <CamposPerfil valores={r?.perfil ?? usuario?.perfil ?? undefined} erros={erros} />
          <div>
            <BotaoEnviar>Salvar perfil</BotaoEnviar>
          </div>
        </Form>
      </Secao>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
