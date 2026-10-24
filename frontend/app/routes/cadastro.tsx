import { Form, Link, redirect } from "react-router";
import type { Route } from "./+types/cadastro";
import { BotaoEnviar, CampoAceite, CampoCodigo, CampoEmail, CampoSenha, CamposPerfil, CartaoConta, MensagemConta } from "~/components/conta";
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
  const r = await chamarConta("/cadastro", { email, senha, ...perfil, aceite: campo(f, "aceite") === "sim", ip: origemDoPedido(request).ip });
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
        painel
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

          <section className="flex flex-col gap-4 border-t border-slate-200 pt-5 dark:border-slate-700">
            <h2 className="font-semibold">Dados de acesso</h2>
            <CampoEmail valor={r?.email} erro={erros.email} />
            <div className="grid gap-4 sm:grid-cols-2">
              <CampoSenha nova erro={erros.senha} />
              <CampoSenha nome="senha2" rotulo="Confirmar senha" nova erro={erros.senha2} />
            </div>
          </section>

          <div className="flex flex-col gap-1 border-t border-slate-200 pt-5 dark:border-slate-700">
            <CampoAceite erro={erros.aceite} />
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
        painel
        etapas={{ titulos: ETAPAS, atual: 1 }}
        titulo="Confirmação de e-mail"
        descricao={
          <div className="flex flex-col gap-3">
            <p>
              Enviamos um e-mail para <strong className="font-medium text-slate-800 dark:text-slate-200">{r.email}</strong>. Digite o código
              da mensagem mais recente.
            </p>
            {/* O site não diz se o e-mail já tem conta (não revela quem está cadastrado): explica o que pode chegar. */}
            <p>
              Se este endereço já tiver uma conta, a mensagem não traz código: traz os links para{" "}
              <Link to="/entrar" className="link">
                entrar
              </Link>{" "}
              ou{" "}
              <Link to="/recuperar-senha" className="link">
                recuperar a senha
              </Link>
              .
            </p>
          </div>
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
          {r.erro && (
            <MensagemConta tom="erro">
              {r.erro} Confira se é o código da mensagem mais recente: um novo pedido troca o código.
            </MensagemConta>
          )}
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
