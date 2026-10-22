import { Form, Link, redirect } from "react-router";
import type { Route } from "./+types/cadastro";
import { BotaoEnviar, CampoCodigo, CampoEmail, CampoSenha, CamposPerfil, CartaoConta, MensagemConta } from "~/components/conta";
import { MetaPagina } from "~/components/compartilhamento";
import {
  campo,
  chamarConta,
  cookieSessao,
  erroDoProblema,
  exigirContas,
  exigirMesmaOrigem,
  lerFormulario,
  mensagemDoProblema,
  origemDoPedido,
  perfilDoFormulario,
  usuarioDaRequisicao,
  type ErroFormulario,
} from "~/lib/conta.server";
import type { PerfilConta, SessaoAberta } from "~/types/conta";

/*
 * Cadastro em duas etapas na mesma página: perfil, e-mail e senha; depois o código de 6 dígitos enviado ao e-mail.
 * A conta só existe depois do código. Se o e-mail já tem conta, a resposta é a mesma (o aviso vai para o e-mail),
 * para a página não revelar quem tem conta. Num erro, os campos voltam preenchidos (menos as senhas) e a mensagem
 * aparece junto do campo que a API apontou.
 */

type Resposta = { etapa: "dados" | "codigo"; email: string; perfil?: Partial<PerfilConta> } & Partial<ErroFormulario>;

const ETAPAS = ["Dados", "Confirmação"];
const CAMPOS_COM_ERRO = new Set(["email", "senha", "senha2", "nome", "nascimento", "uf", "perfil", "aceite"]);

export async function loader({ request }: Route.LoaderArgs) {
  exigirContas();
  if (await usuarioDaRequisicao(request)) throw redirect("/conta");
  return null;
}

export async function action({ request }: Route.ActionArgs): Promise<Resposta | Response> {
  exigirContas();
  exigirMesmaOrigem(request);
  const f = await lerFormulario(request);
  const email = campo(f, "email");
  if (campo(f, "intencao") === "confirmar") {
    const r = await chamarConta<SessaoAberta>("/cadastro/confirmar", { email, codigo: campo(f, "codigo").trim(), ...origemDoPedido(request) });
    if (!r.ok) return { etapa: "codigo", email, erro: mensagemDoProblema(r.problema) };
    return redirect("/conta?aviso=bem-vindo", { headers: { "Set-Cookie": cookieSessao(r.dados.sessao) } });
  }
  const perfil = perfilDoFormulario(f);
  const devolver = (e: ErroFormulario): Resposta => ({ etapa: "dados", email, perfil: { ...perfil, nascimento: perfil.nascimento ?? undefined }, ...e });
  const senha = campo(f, "senha");
  if (senha !== campo(f, "senha2")) return devolver({ erro: "As duas senhas não são iguais.", campo: "senha2" });
  if (campo(f, "aceite") !== "sim") return devolver({ erro: "Aceite a Política de privacidade para continuar.", campo: "aceite" });
  const r = await chamarConta("/cadastro", { email, senha, ...perfil, ip: origemDoPedido(request).ip });
  if (!r.ok) return devolver(erroDoProblema(r.problema));
  return { etapa: "codigo", email };
}

export default function Cadastro({ actionData }: Route.ComponentProps) {
  const r = actionData as Resposta | undefined;
  if (r?.etapa === "codigo") return <ConfirmarEmail r={r} />;
  const erros: Record<string, string> = r?.campo && r.erro ? { [r.campo]: r.erro } : {};
  const erroGeral = r?.erro && !(r.campo && CAMPOS_COM_ERRO.has(r.campo)) ? r.erro : null;
  return (
    <>
      <MetaPagina titulo="Criar conta" indexar={false} />
      <CartaoConta
        largo
        etapas={{ titulos: ETAPAS, atual: 0 }}
        titulo="Criar conta"
        rodape={
          <p>
            Já possui conta?{" "}
            <Link to="/entrar" className="link">
              Entrar
            </Link>
          </p>
        }
      >
        <Form method="post" className="flex flex-col gap-6">
          {erroGeral && <MensagemConta tom="erro">{erroGeral}</MensagemConta>}
          {r?.erro && !erroGeral && <MensagemConta tom="erro">Verifique o campo indicado.</MensagemConta>}

          <section className="flex flex-col gap-4">
            <h2 className="font-semibold">Dados pessoais</h2>
            <CamposPerfil valores={r?.perfil} erros={erros} />
          </section>

          <section className="flex flex-col gap-4 border-t border-slate-200 pt-5 dark:border-slate-800">
            <h2 className="font-semibold">Dados de acesso</h2>
            <CampoEmail valor={r?.email} erro={erros.email} />
            <div className="grid gap-4 sm:grid-cols-2">
              <CampoSenha nova erro={erros.senha} />
              <CampoSenha nome="senha2" rotulo="Confirmar senha" nova erro={erros.senha2} />
            </div>
          </section>

          <div className="flex flex-col gap-1 border-t border-slate-200 pt-5 dark:border-slate-800">
            <label className="flex items-start gap-2.5 text-sm">
              <input type="checkbox" name="aceite" value="sim" required className="mt-0.5 accent-destaque-700" aria-invalid={erros.aceite ? true : undefined} />
              <span>
                Li e aceito a{" "}
                <Link to="/privacidade" target="_blank" className="link">
                  Política de privacidade
                </Link>
                .
              </span>
            </label>
            {erros.aceite && <p className="text-xs font-medium text-red-700 dark:text-red-300">{erros.aceite}</p>}
          </div>

          <div>
            <BotaoEnviar>Continuar</BotaoEnviar>
          </div>
        </Form>
      </CartaoConta>
    </>
  );
}

function ConfirmarEmail({ r }: { r: Resposta }) {
  return (
    <>
      <MetaPagina titulo="Confirmação de e-mail" indexar={false} />
      <CartaoConta
        etapas={{ titulos: ETAPAS, atual: 1 }}
        titulo="Confirmação de e-mail"
        descricao={
          <>
            Código de verificação enviado para <strong className="font-medium text-slate-800 dark:text-slate-200">{r.email}</strong>.
          </>
        }
        rodape={
          <p>
            <Link to="/cadastro" reloadDocument className="link">
              Solicitar novo código
            </Link>
          </p>
        }
      >
        <Form method="post" className="flex flex-col gap-4">
          {r.erro && <MensagemConta tom="erro">{r.erro}</MensagemConta>}
          <input type="hidden" name="intencao" value="confirmar" />
          <input type="hidden" name="email" value={r.email} />
          <CampoCodigo />
          <div>
            <BotaoEnviar>Confirmar</BotaoEnviar>
          </div>
        </Form>
      </CartaoConta>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
