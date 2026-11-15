import { Form, redirect } from "react-router";
import type { Route } from "./+types/dados";
import { BotaoEnviar, CampoCodigo, CampoEmail, CampoSenha, MensagemConta } from "~/components/conta";
import { MetaPagina } from "~/components/compartilhamento";
import { IconeBaixar } from "~/components/icones";
import { Secao } from "~/components/ui";
import { campo, lerFormulario, chamarConta, cookieSessaoApagado, exigirMesmaOrigem, exigirUsuario, mensagemDoProblema, origemDoPedido } from "~/lib/conta.server";

/*
 * Troca de e-mail e exclusão da conta: as duas pedem a senha atual e depois o código de 6 dígitos (enviado ao
 * e-mail novo na troca; ao e-mail da conta na exclusão). Cada formulário diz a qual seção pertence (intencao).
 */

type Resposta = { secao: "email" | "exclusao"; etapa: "inicio" | "codigo" | "feito"; erro?: string; novoEmail?: string };

export async function loader({ request }: Route.LoaderArgs) {
  await exigirUsuario(request);
  return null;
}

export async function action({ request }: Route.ActionArgs): Promise<Resposta | Response> {
  exigirMesmaOrigem(request);
  const { token } = await exigirUsuario(request);
  const f = await lerFormulario(request);
  const { ip } = origemDoPedido(request);
  const codigo = campo(f, "codigo").trim();
  switch (campo(f, "intencao")) {
    case "trocar-email": {
      const novoEmail = campo(f, "novoEmail");
      const r = await chamarConta("/email/trocar", { sessao: token, senha: campo(f, "senha"), novoEmail, ip });
      return r.ok ? { secao: "email", etapa: "codigo", novoEmail } : { secao: "email", etapa: "inicio", novoEmail, erro: mensagemDoProblema(r.problema) };
    }
    case "confirmar-email": {
      const novoEmail = campo(f, "novoEmail");
      const r = await chamarConta("/email/trocar/confirmar", { sessao: token, codigo });
      return r.ok ? { secao: "email", etapa: "feito", novoEmail } : { secao: "email", etapa: "codigo", novoEmail, erro: mensagemDoProblema(r.problema) };
    }
    case "excluir": {
      const r = await chamarConta("/excluir", { sessao: token, senha: campo(f, "senha"), ip });
      return r.ok ? { secao: "exclusao", etapa: "codigo" } : { secao: "exclusao", etapa: "inicio", erro: mensagemDoProblema(r.problema) };
    }
    case "confirmar-exclusao": {
      const r = await chamarConta("/excluir/confirmar", { sessao: token, codigo });
      if (!r.ok) return { secao: "exclusao", etapa: "codigo", erro: mensagemDoProblema(r.problema) };
      return redirect("/entrar?aviso=conta-excluida", { headers: { "Set-Cookie": cookieSessaoApagado() } });
    }
    default:
      return { secao: "email", etapa: "inicio", erro: "Pedido não reconhecido." };
  }
}

export default function DadosConta({ actionData }: Route.ComponentProps) {
  const r = actionData as Resposta | undefined;
  const email = r?.secao === "email" ? r : undefined;
  const exclusao = r?.secao === "exclusao" ? r : undefined;
  return (
    <>
      <MetaPagina titulo="Dados e privacidade" indexar={false} />

      <div className="grid items-start gap-6 xl:grid-cols-2">
        <Secao titulo="Alterar e-mail">
          {email?.etapa === "feito" ? (
            <MensagemConta tom="aviso">E-mail alterado para {email.novoEmail}.</MensagemConta>
          ) : email?.etapa === "codigo" ? (
            <Form method="post" className="flex max-w-md flex-col gap-4">
              <MensagemConta tom="aviso">Código de verificação enviado para {email.novoEmail}.</MensagemConta>
              {email.erro && <MensagemConta tom="erro">{email.erro}</MensagemConta>}
              <input type="hidden" name="intencao" value="confirmar-email" />
              <input type="hidden" name="novoEmail" value={email.novoEmail} />
              <CampoCodigo />
              <div>
                <BotaoEnviar>Confirmar</BotaoEnviar>
              </div>
            </Form>
          ) : (
            <Form method="post" className="flex max-w-md flex-col gap-4">
              {email?.erro && <MensagemConta tom="erro">{email.erro}</MensagemConta>}
              <input type="hidden" name="intencao" value="trocar-email" />
              <CampoEmail nome="novoEmail" rotulo="Novo e-mail" valor={email?.novoEmail} />
              <CampoSenha rotulo="Senha atual" />
              <div>
                <BotaoEnviar>Enviar código</BotaoEnviar>
              </div>
            </Form>
          )}
        </Secao>

        <Secao titulo="Exportar dados" descricao="Cópia dos dados da conta em formato JSON.">
          <a href="/conta/exportar" download className="botao">
            <IconeBaixar /> Baixar JSON
          </a>
        </Secao>

        <Secao
          titulo="Excluir conta"
          descricao="Exclui permanentemente a conta e os dados associados."
        >
          {exclusao?.etapa === "codigo" ? (
            <Form method="post" className="flex max-w-md flex-col gap-4">
              <MensagemConta tom="aviso">Código de verificação enviado para o e-mail da conta.</MensagemConta>
              {exclusao.erro && <MensagemConta tom="erro">{exclusao.erro}</MensagemConta>}
              <input type="hidden" name="intencao" value="confirmar-exclusao" />
              <CampoCodigo />
              <div>
                <BotaoEnviar perigo>Excluir conta</BotaoEnviar>
              </div>
            </Form>
          ) : (
            <Form method="post" className="flex max-w-md flex-col gap-4">
              {exclusao?.erro && <MensagemConta tom="erro">{exclusao.erro}</MensagemConta>}
              <input type="hidden" name="intencao" value="excluir" />
              <CampoSenha rotulo="Senha atual" />
              <div>
                <BotaoEnviar perigo>Continuar</BotaoEnviar>
              </div>
            </Form>
          )}
        </Secao>
      </div>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
