import { Form, redirect, useRouteLoaderData, useSearchParams } from "react-router";
import type { Route } from "./+types/perfil";
import type { loader as contaLoader } from "./layout";
import { BotaoEnviar, CampoAceite, CamposPerfil, MensagemConta } from "~/components/conta";
import { MetaPagina } from "~/components/compartilhamento";
import { Secao } from "~/components/ui";
import {
  campo,
  chamarConta,
  erroDoProblema,
  exigirMesmaOrigem,
  exigirUsuario,
  lerFormulario,
  perfilDoFormulario,
  voltaSegura,
  type ErroFormulario,
} from "~/lib/conta.server";
import { contaIncompleta, type PerfilConta } from "~/types/conta";

/*
 * Perfil da conta. Também é a etapa obrigatória de contas sem perfil ou sem o aceite dos termos vigentes: a área
 * da conta e a entrada levam para cá, e ao salvar a pessoa segue para onde ia (?volta=).
 */

type Resposta = { aviso?: string; perfil?: Partial<PerfilConta> } & Partial<ErroFormulario>;

export async function loader({ request }: Route.LoaderArgs) {
  await exigirUsuario(request);
  return null;
}

export async function action({ request }: Route.ActionArgs): Promise<Resposta | Response> {
  exigirMesmaOrigem(request);
  const { usuario, token } = await exigirUsuario(request);
  const f = await lerFormulario(request);
  const perfil = perfilDoFormulario(f);
  const r = await chamarConta("/perfil", { sessao: token, ...perfil, aceite: campo(f, "aceite") === "sim" });
  if (!r.ok) return { ...erroDoProblema(r.problema), perfil: { ...perfil, nascimento: perfil.nascimento ?? undefined } };
  if (contaIncompleta(usuario)) return redirect(voltaSegura(new URL(request.url).searchParams.get("volta")));
  return { aviso: "Perfil atualizado." };
}

export default function Perfil({ actionData }: Route.ComponentProps) {
  const usuario = useRouteLoaderData<typeof contaLoader>("routes/conta/layout")?.usuario;
  const [busca] = useSearchParams();
  const r = actionData as Resposta | undefined;
  const erros: Record<string, string> = r?.campo && r.erro ? { [r.campo]: r.erro } : {};
  const incompleta = usuario ? contaIncompleta(usuario) : false;
  return (
    <>
      <MetaPagina titulo="Perfil" indexar={false} />
      {incompleta && !r && (
        <MensagemConta tom="aviso">
          {usuario?.perfil ? "Os Termos de uso e a Política de privacidade foram atualizados." : "Complete o perfil para continuar."}
        </MensagemConta>
      )}
      {r?.aviso && <MensagemConta tom="aviso">{r.aviso}</MensagemConta>}
      {r?.erro && !r.campo && <MensagemConta tom="erro">{r.erro}</MensagemConta>}
      <Secao titulo="Perfil">
        {/* key: depois de salvar, os campos voltam aos valores gravados. */}
        <Form method="post" action={`/conta/perfil${busca.size ? `?${busca}` : ""}`} className="flex max-w-2xl flex-col gap-5" key={JSON.stringify(usuario?.perfil)}>
          <CamposPerfil valores={r?.perfil ?? usuario?.perfil ?? undefined} erros={erros} />
          {usuario?.aceitePendente && <CampoAceite erro={erros.aceite} />}
          <div>
            <BotaoEnviar>{incompleta ? "Continuar" : "Salvar"}</BotaoEnviar>
          </div>
        </Form>
      </Secao>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
