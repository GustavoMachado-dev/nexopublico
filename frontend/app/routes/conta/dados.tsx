import { Form, Link, redirect } from "react-router";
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

      <Secao titulo="Trocar o e-mail" descricao="O e-mail novo recebe um código; a troca só vale depois dele. O endereço antigo recebe um aviso da troca.">
        {email?.etapa === "feito" ? (
          <MensagemConta tom="aviso">E-mail trocado para {email.novoEmail}.</MensagemConta>
        ) : email?.etapa === "codigo" ? (
          <Form method="post" className="flex max-w-md flex-col gap-4">
            <MensagemConta tom="aviso">Se {email.novoEmail} puder ser usado, enviamos um código para ele.</MensagemConta>
            {email.erro && <MensagemConta tom="erro">{email.erro}</MensagemConta>}
            <input type="hidden" name="intencao" value="confirmar-email" />
            <input type="hidden" name="novoEmail" value={email.novoEmail} />
            <CampoCodigo />
            <div>
              <BotaoEnviar>Confirmar a troca</BotaoEnviar>
            </div>
          </Form>
        ) : (
          <Form method="post" className="flex max-w-md flex-col gap-4">
            {email?.erro && <MensagemConta tom="erro">{email.erro}</MensagemConta>}
            <input type="hidden" name="intencao" value="trocar-email" />
            <CampoEmail nome="novoEmail" rotulo="E-mail novo" valor={email?.novoEmail} />
            <CampoSenha rotulo="Senha atual" />
            <div>
              <BotaoEnviar>Enviar código</BotaoEnviar>
            </div>
          </Form>
        )}
      </Secao>

      <Secao
        titulo="Exportar os dados"
        descricao="Um arquivo JSON com tudo o que a conta guarda sobre você: e-mail, perfil (nome, nascimento, UF e perfil de uso), datas de criação e da última entrada e as sessões abertas. A senha não é exportada (só o hash é guardado, e ele não é exportado)."
      >
        <a href="/conta/exportar" download className="botao">
          <IconeBaixar /> Baixar JSON
        </a>
      </Secao>

      <Secao
        titulo="Excluir a conta"
        descricao={
          <>
            Apaga o e-mail, o perfil, o hash da senha, as sessões e os códigos na hora; não pode ser desfeita. Os registros de envio de e-mail ficam sem
            identificação da conta e são apagados em até 90 dias. Detalhes em{" "}
            <Link to="/privacidade" className="link">
              dados guardados e cookies
            </Link>
            .
          </>
        }
      >
        {exclusao?.etapa === "codigo" ? (
          <Form method="post" className="flex max-w-md flex-col gap-4">
            <MensagemConta tom="aviso">Enviamos um código para o e-mail da conta. Ele confirma a exclusão.</MensagemConta>
            {exclusao.erro && <MensagemConta tom="erro">{exclusao.erro}</MensagemConta>}
            <input type="hidden" name="intencao" value="confirmar-exclusao" />
            <CampoCodigo />
            <div>
              <BotaoEnviar perigo>Excluir a conta definitivamente</BotaoEnviar>
            </div>
          </Form>
        ) : (
          <Form method="post" className="flex max-w-md flex-col gap-4">
            {exclusao?.erro && <MensagemConta tom="erro">{exclusao.erro}</MensagemConta>}
            <input type="hidden" name="intencao" value="excluir" />
            <CampoSenha rotulo="Senha atual" />
            <div>
              <BotaoEnviar perigo>Enviar código de exclusão</BotaoEnviar>
            </div>
          </Form>
        )}
      </Secao>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
