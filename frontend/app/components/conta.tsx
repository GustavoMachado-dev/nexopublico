import type { InputHTMLAttributes, ReactNode } from "react";
import { useNavigation } from "react-router";
import { IconeAlerta, IconeInfo } from "./icones";

/*
 * Peças dos formulários de conta. Os formulários são <Form method="post"> e funcionam sem JavaScript: a action
 * responde com a próxima etapa (código, senha nova) ou com o erro, e a página é desenhada de novo.
 */

/** Limites de PoliticaSenha no backend. */
export const SENHA_MINIMO = 10;
export const SENHA_MAXIMO = 128;

/** Cartão estreito e centralizado das páginas de entrar, cadastrar e recuperar a senha. */
export function CartaoConta({ titulo, descricao, children, rodape }: { titulo: string; descricao?: ReactNode; children: ReactNode; rodape?: ReactNode }) {
  return (
    <div className="mx-auto max-w-md py-4 sm:py-8">
      <div className="cartao p-5 sm:p-6">
        <h1 className="text-xl font-semibold tracking-tight">{titulo}</h1>
        {descricao && <div className="suave mt-1.5 text-sm text-pretty">{descricao}</div>}
        <div className="mt-5">{children}</div>
      </div>
      {rodape && <div className="suave mt-4 space-y-1 text-center text-sm">{rodape}</div>}
    </div>
  );
}

export function CampoConta({ rotulo, ajuda, ...input }: { rotulo: string; ajuda?: ReactNode } & InputHTMLAttributes<HTMLInputElement>) {
  const id = `campo-${input.name}`;
  return (
    <div className="flex flex-col gap-1">
      <label htmlFor={id} className="text-sm font-medium">
        {rotulo}
      </label>
      <input id={id} className="campo w-full" {...input} aria-describedby={ajuda ? `${id}-ajuda` : undefined} />
      {ajuda && (
        <p id={`${id}-ajuda`} className="suave text-xs">
          {ajuda}
        </p>
      )}
    </div>
  );
}

/** Senha atual ou nova; a nova traz os limites como ajuda (ajuda={null} tira o texto, no campo de repetir). */
export function CampoSenha({ nome = "senha", rotulo = "Senha", nova = false, ajuda }: { nome?: string; rotulo?: string; nova?: boolean; ajuda?: ReactNode | null }) {
  return (
    <CampoConta
      rotulo={rotulo}
      name={nome}
      type="password"
      required
      maxLength={SENHA_MAXIMO}
      minLength={nova ? SENHA_MINIMO : undefined}
      autoComplete={nova ? "new-password" : "current-password"}
      ajuda={ajuda !== undefined ? ajuda : nova ? `De ${SENHA_MINIMO} a ${SENHA_MAXIMO} caracteres. Senhas que aparecem em vazamentos conhecidos são recusadas.` : undefined}
    />
  );
}

export function CampoEmail({ nome = "email", rotulo = "E-mail", valor }: { nome?: string; rotulo?: string; valor?: string }) {
  return <CampoConta rotulo={rotulo} name={nome} type="email" required maxLength={254} autoComplete="email" defaultValue={valor} />;
}

/** Código de 6 dígitos enviado por e-mail (autocomplete one-time-code: o celular pode sugeri-lo). */
export function CampoCodigo() {
  return (
    <CampoConta
      rotulo="Código de 6 dígitos"
      name="codigo"
      required
      inputMode="numeric"
      pattern="[0-9]{6}"
      maxLength={6}
      autoComplete="one-time-code"
      className="campo w-full font-mono tracking-[0.3em]"
      ajuda="O código vale por 10 minutos e aceita até 5 tentativas."
    />
  );
}

export function MensagemConta({ tom, children }: { tom: "erro" | "aviso"; children: ReactNode }) {
  const erro = tom === "erro";
  return (
    <div
      role={erro ? "alert" : "status"}
      className={`flex items-start gap-2 rounded-lg border px-3 py-2 text-sm ${
        erro
          ? "border-red-200 bg-red-50 text-red-800 dark:border-red-900 dark:bg-red-950/50 dark:text-red-200"
          : "border-destaque-200 bg-destaque-50 text-destaque-900 dark:border-destaque-900 dark:bg-destaque-950/50 dark:text-destaque-100"
      }`}
    >
      {erro ? <IconeAlerta className="mt-0.5" /> : <IconeInfo className="mt-0.5" />}
      <span>{children}</span>
    </div>
  );
}

/** Botão de envio; desabilitado enquanto o formulário está sendo enviado (com JavaScript). */
export function BotaoEnviar({ children, perigo = false, nome, valor }: { children: ReactNode; perigo?: boolean; nome?: string; valor?: string }) {
  const enviando = useNavigation().state === "submitting";
  return (
    <button
      type="submit"
      name={nome}
      value={valor}
      disabled={enviando}
      className={perigo ? "botao border-red-300 text-red-700 hover:bg-red-50 dark:border-red-900 dark:text-red-300 dark:hover:bg-red-950" : "botao-primario disabled:opacity-60"}
    >
      {children}
    </button>
  );
}
