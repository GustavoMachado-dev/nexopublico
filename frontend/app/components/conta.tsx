import { useEffect, useState, type InputHTMLAttributes, type ReactNode } from "react";
import { Form, Link, useFetcher, useLocation, useNavigation, useRouteLoaderData } from "react-router";
import type { loader as rootLoader } from "~/root";
import { TEXT_SIZE_KEY, rootSource, TEXT_SIZES, type TextSize } from "~/lib/exibicao";
import { maxBirth, PROFILES, STATES } from "~/lib/perfil";
import type { AccountProfile, FollowTargetType } from "~/types/conta";
import { Selection } from "./controles";
import { IconAlert, IconKey, IconDocument, IconInfo, IconBell } from "./icones";

/*
 * Peças dos formulários de conta. Os formulários são <Form method="post"> e funcionam sem JavaScript: a action
 * responde com a próxima etapa (código, senha nova) ou com o erro, e a página é desenhada de novo.
 */

/** Limites de PoliticaSenha no backend. */
export const MIN_PASSWORD = 10;
export const MAX_PASSWORD = 128;

/**
 * Telas de acesso (entrar, cadastro, recuperar senha). Com `painel`, duas metades da grade (6 + 6): à esquerda, o
 * painel da marca com o que a conta permite; à direita, o formulário. No celular, o formulário vem primeiro.
 */
export function AccountCard({
  titulo: title,
  descricao: description,
  children,
  rodape: footer,
  largo: wide = false,
  etapas: steps,
  painel: panel = false,
}: {
  titulo: string;
  descricao?: ReactNode;
  children: ReactNode;
  rodape?: ReactNode;
  largo?: boolean;
  etapas?: { titulos: string[]; atual: number };
  painel?: boolean;
}) {
  const formElement = (
    <div className="flex flex-col justify-center p-6 sm:p-9">
      {steps && <Steps {...steps} />}
      <h1 className="text-2xl font-semibold tracking-tight">{title}</h1>
      {description && <div className="suave mt-3 text-sm text-pretty">{description}</div>}
      <div className="mt-6">{children}</div>
      {footer && <div className="suave mt-6 space-y-1 border-t border-slate-200 pt-6 text-sm dark:border-slate-700">{footer}</div>}
    </div>
  );
  if (!panel) {
    return (
      <div className={`mx-auto py-6 ${wide ? "max-w-2xl" : "max-w-md"}`}>
        <div className="cartao">{formElement}</div>
      </div>
    );
  }
  return (
    <div className="mx-auto max-w-5xl py-6">
      <div className="cartao grid overflow-hidden lg:grid-cols-2">
        <div className="lg:order-2">{formElement}</div>
        <AccountPanel />
      </div>
    </div>
  );
}

/** O que a conta permite, sobre o verde da marca. Os dados do site são abertos: a conta só acrescenta comodidades. */
function AccountPanel() {
  const items = [
    { Icone: IconBell, titulo: "Seguir e ser avisado", texto: "Deputados, proposições e temas: as novidades chegam por e-mail, na frequência que você escolher." },
    { Icone: IconDocument, titulo: "Guardar relatórios", texto: "Os relatórios gerados com IA ficam salvos na sua conta." },
    { Icone: IconKey, titulo: "Chave de API pessoal", texto: "Para usar a API do NexoPúblico em seus próprios programas." },
  ];
  return (
    <aside className="relative flex flex-col gap-6 overflow-hidden bg-linear-to-br from-marca-800 to-marca-950 p-6 text-white sm:p-9 lg:order-1">
      {/* Faixa amarela no alto, como a do logo. */}
      <span className="absolute inset-x-0 top-0 h-1 bg-ouro-400" aria-hidden="true" />
      <div className="flex items-center gap-3">
        <img src="/marca/emblema.webp" alt="" width={44} height={44} className="size-11 rounded-lg bg-white/95 p-1" />
        <span className="text-xl font-extrabold tracking-tight">
          Nexo<span className="text-ouro-300">Público</span>
        </span>
      </div>
      <p className="text-lg font-medium text-pretty text-marca-50">Gastos, votos e projetos da Câmara, com a fonte de cada número.</p>
      <ul className="flex flex-col gap-6">
        {items.map(({ Icone: Icon, titulo: title, texto: text }) => (
          <li key={title} className="flex gap-3">
            <span className="flex size-9 shrink-0 items-center justify-center rounded-lg bg-white/10 text-ouro-300">
              <Icon className="size-5" />
            </span>
            <span className="flex flex-col gap-0.5">
              <span className="font-semibold">{title}</span>
              <span className="text-sm text-marca-100">{text}</span>
            </span>
          </li>
        ))}
      </ul>
      <p className="mt-auto border-t border-white/15 pt-6 text-sm text-marca-100">
        Todos os dados do site continuam abertos sem conta.
      </p>
    </aside>
  );
}

/** Erro de um campo: aparece abaixo dele, em vermelho, e marca o campo como inválido. */
type FieldError = { erro?: string | null };

const INVALID_CLASS = "border-red-400 dark:border-red-700";

function Label({ id, texto: text, ajuda: help, erro: error }: { id: string; texto: string; ajuda?: ReactNode; erro?: string | null }) {
  return (
    <>
      <label htmlFor={id} className="text-sm font-medium">
        {text}
      </label>
      {error && (
        <p id={`${id}-erro`} className="order-last text-xs font-medium text-red-700 dark:text-red-300">
          {error}
        </p>
      )}
      {help && (
        <p id={`${id}-ajuda`} className="suave order-last text-xs">
          {help}
        </p>
      )}
    </>
  );
}

function describedBy(id: string, help: ReactNode, error?: string | null) {
  return [error && `${id}-erro`, help && `${id}-ajuda`].filter(Boolean).join(" ") || undefined;
}

/** Etapas de um fluxo (cadastro): números com o título, a atual em destaque. */
function Steps({ titulos: titles, atual: current }: { titulos: string[]; atual: number }) {
  return (
    <ol className="mb-3 flex flex-wrap items-center gap-x-3 gap-y-1 text-sm" aria-label="Etapas">
      {titles.map((t, i) => (
        <li key={t} className="flex items-center gap-2" aria-current={i === current ? "step" : undefined}>
          <span
            className={`grid size-6 place-items-center rounded-full text-xs font-semibold ${
              i === current ? "bg-destaque-700 text-white dark:bg-destaque-500 dark:text-slate-950" : i < current ? "bg-destaque-100 text-destaque-800 dark:bg-destaque-900 dark:text-destaque-100" : "bg-slate-200 text-slate-600 dark:bg-slate-800 dark:text-slate-400"
            }`}
          >
            {i + 1}
          </span>
          <span className={i === current ? "font-medium" : "suave"}>{t}</span>
          {i < titles.length - 1 && <span aria-hidden="true" className="suave">›</span>}
        </li>
      ))}
    </ol>
  );
}

export function AccountField({ rotulo: label, ajuda: help, erro: error, ...input }: { rotulo: string; ajuda?: ReactNode } & FieldError & InputHTMLAttributes<HTMLInputElement>) {
  const id = `campo-${input.name}`;
  return (
    <div className="flex flex-col gap-1">
      <Label id={id} texto={label} ajuda={help} erro={error} />
      <input
        id={id}
        {...input}
        className={`${input.className ?? "campo w-full"} ${error ? INVALID_CLASS : ""}`}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(id, help, error)}
      />
    </div>
  );
}

export function PasswordField({ nome: name = "senha", rotulo: label = "Senha", nova: newOne = false, ajuda: help, erro: error }: { nome?: string; rotulo?: string; nova?: boolean; ajuda?: ReactNode } & FieldError) {
  return (
    <AccountField
      erro={error}
      rotulo={label}
      name={name}
      type="password"
      required
      maxLength={MAX_PASSWORD}
      minLength={newOne ? MIN_PASSWORD : undefined}
      autoComplete={newOne ? "new-password" : "current-password"}
      ajuda={help}
    />
  );
}

export function EmailField({ nome: name = "email", rotulo: label = "E-mail", valor: value, erro: error, ajuda: help }: { nome?: string; rotulo?: string; valor?: string; ajuda?: ReactNode } & FieldError) {
  return <AccountField rotulo={label} name={name} type="email" required maxLength={254} autoComplete="email" defaultValue={value} erro={error} ajuda={help} />;
}

/**
 * Nome completo, data de nascimento, UF e perfil de uso: no cadastro e na aba Perfil. `erros` vem do campo que o
 * backend apontou (nome, nascimento, uf, perfil).
 */
export function ProfileFields({ valores: values, erros: errors = {} }: { valores?: Partial<AccountProfile>; erros?: Record<string, string> }) {
  const today = useRouteLoaderData<typeof rootLoader>("root")?.hoje;
  return (
    <div className="flex flex-col gap-4">
      <AccountField
        rotulo="Nome completo"
        name="nome"
        required
        maxLength={120}
        autoComplete="name"
        defaultValue={values?.nome}
        erro={errors.nome}
      />
      <div className="grid gap-4 sm:grid-cols-2">
        <AccountField
          rotulo="Data de nascimento"
          name="nascimento"
          type="date"
          required
          min="1900-01-01"
          max={today ? maxBirth(today) : undefined}
          autoComplete="bday"
          defaultValue={values?.nascimento}
          erro={errors.nascimento}
        />
        <div className="flex flex-col gap-1">
          <Selection
            nome="uf"
            rotulo="UF de residência"
            todos="Selecione"
            obrigatorio
            valor={values?.uf ?? ""}
            opcoes={STATES.map((u) => ({ valor: u.sigla, texto: u.nome, detalhe: u.sigla }))}
          />
          {errors.uf && <p className="text-xs font-medium text-red-700 dark:text-red-300">{errors.uf}</p>}
        </div>
      </div>
      <fieldset aria-describedby={errors.perfil ? "perfil-erro" : undefined}>
        <legend className="text-sm font-medium">Perfil de uso</legend>
        {errors.perfil && (
          <p id="perfil-erro" className="mt-1 text-xs font-medium text-red-700 dark:text-red-300">
            {errors.perfil}
          </p>
        )}
        <div className="mt-2 grid gap-2 sm:grid-cols-2">
          {PROFILES.map((p) => (
            <label
              key={p.valor}
              className="flex cursor-pointer items-center gap-2.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm hover:border-destaque-400 has-checked:border-destaque-600 has-checked:bg-destaque-50 dark:border-slate-700 dark:bg-slate-900 dark:has-checked:border-destaque-400 dark:has-checked:bg-destaque-950/60"
            >
              <input type="radio" name="perfil" value={p.valor} required defaultChecked={values?.perfil === p.valor} className="accent-destaque-700" />
              <span className="font-medium">{p.titulo}</span>
            </label>
          ))}
        </div>
      </fieldset>
    </div>
  );
}

/** Código de 6 dígitos enviado por e-mail (autocomplete one-time-code: o celular pode sugeri-lo). */
export function CodeField() {
  return (
    <AccountField
      rotulo="Código de verificação"
      name="codigo"
      required
      inputMode="numeric"
      pattern="[0-9]{6}"
      maxLength={6}
      autoComplete="one-time-code"
      className="campo w-full font-mono tracking-[0.3em]"
    />
  );
}

export function AccountMessage({ tom: tone, children }: { tom: "erro" | "aviso"; children: ReactNode }) {
  const error = tone === "erro";
  return (
    <div
      role={error ? "alert" : "status"}
      className={`flex items-start gap-2 rounded-lg border px-3 py-2 text-sm ${
        error
          ? "border-red-200 bg-red-50 text-red-800 dark:border-red-900 dark:bg-red-950/50 dark:text-red-200"
          : "border-destaque-200 bg-destaque-50 text-destaque-900 dark:border-destaque-900 dark:bg-destaque-950/50 dark:text-destaque-100"
      }`}
    >
      {error ? <IconAlert className="mt-0.5" /> : <IconInfo className="mt-0.5" />}
      <span>{children}</span>
    </div>
  );
}

/** Botão de envio; desabilitado enquanto o formulário está sendo enviado (com JavaScript). */
export function SubmitButton({ children, perigo: danger = false, nome: name, valor: value }: { children: ReactNode; perigo?: boolean; nome?: string; valor?: string }) {
  const sending = useNavigation().state === "submitting";
  return (
    <button
      type="submit"
      name={name}
      value={value}
      disabled={sending}
      className={danger ? "botao border-red-300 text-red-700 hover:bg-red-50 dark:border-red-900 dark:text-red-300 dark:hover:bg-red-950" : "botao-primario disabled:opacity-60"}
    >
      {children}
    </button>
  );
}

/** Aceite dos Termos de uso e da Política de privacidade (abrem em outra aba, para não perder o formulário). */
export function AcceptanceField({ erro: error }: FieldError) {
  return (
    <div className="flex flex-col gap-1">
      <label className="flex items-start gap-2.5 text-sm">
        <input type="checkbox" name="aceite" value="sim" required className="mt-0.5 accent-destaque-700" aria-invalid={error ? true : undefined} />
        <span>
          Li e aceito os{" "}
          <Link to="/termos" target="_blank" className="link">
            Termos de uso
          </Link>{" "}
          e a{" "}
          <Link to="/privacidade" target="_blank" className="link">
            Política de privacidade
          </Link>
          .
        </span>
      </label>
      {error && <p className="text-xs font-medium text-red-700 dark:text-red-300">{error}</p>}
    </div>
  );
}

/**
 * Seguir um item para receber as novidades por e-mail. Não aparece com as contas desligadas.
 *
 * seguindo: estado vindo do loader (estaSeguindo), ou null sem sessão, quando o clique leva a /entrar e volta.
 * Omitido nas páginas com cache no navegador: o estado vem de /conta/seguimentos, numa consulta compartilhada
 * por todos os botões da página e refeita depois de cada envio.
 */
/** principal: a ação principal da página (botão cheio mesmo antes de seguir). */
export function FollowButton({
  tipo: kind,
  alvo: target = "",
  seguindo: following,
  descricao: description,
  principal = false,
}: {
  tipo: FollowTargetType;
  alvo?: string | number;
  seguindo?: boolean | null;
  descricao: string;
  principal?: boolean;
}) {
  const root = useRouteLoaderData<typeof rootLoader>("root");
  const { pathname, search } = useLocation();
  const sending = useNavigation().formAction === "/seguir";
  const query = useFetcher<{ chaves: string[] | null }>({ key: "seguimentos" });
  const runQuery = following === undefined && root?.contas && root.usuario != null;
  useEffect(() => {
    if (runQuery && query.state === "idle" && !query.data) query.load("/conta/seguimentos");
  }, [runQuery, query]);
  if (!root?.contas) return null;
  if (following === undefined) following = root.usuario ? (query.data?.chaves?.includes(`${kind}:${target}`) ?? false) : null;
  return (
    <Form method="post" action="/seguir" preventScrollReset>
      <input type="hidden" name="tipo" value={kind} />
      <input type="hidden" name="alvo" value={String(target)} />
      <input type="hidden" name="volta" value={pathname + search} />
      {following && <input type="hidden" name="acao" value="deixar" />}
      <button
        type="submit"
        disabled={sending}
        aria-pressed={following ?? false}
        title={following ? "Deixar de receber as novidades por e-mail" : description}
        className={`${following || principal ? "botao-primario" : "botao"} disabled:opacity-60`}
      >
        <IconBell className={following ? "fill-current" : undefined} />
        {following ? "Seguindo" : "Seguir"}
      </button>
    </Form>
  );
}

/**
 * Tamanho do texto (lib/exibicao.ts). Aplica na hora, sem recarregar, e guarda no navegador. Depende de JavaScript,
 * como a troca de tema.
 */
export function TextSizeChoice() {
  const [current, setCurrent] = useState<TextSize>("padrao");
  useEffect(() => {
    try {
      const saved = localStorage.getItem(TEXT_SIZE_KEY);
      if (TEXT_SIZES.some((t) => t.valor === saved)) setCurrent(saved as TextSize);
    } catch {
      // Sem localStorage (modo privado): fica o padrão.
    }
  }, []);
  function choose(value: TextSize) {
    setCurrent(value);
    document.documentElement.style.fontSize = rootSource(value);
    try {
      if (value === "padrao") localStorage.removeItem(TEXT_SIZE_KEY);
      else localStorage.setItem(TEXT_SIZE_KEY, value);
    } catch {
      // Sem localStorage (modo privado): vale só para esta página.
    }
  }
  return (
    <fieldset>
      <legend className="rotulo mb-2">Tamanho do texto</legend>
      <div className="trilho-segmentos max-w-xl">
        {TEXT_SIZES.map((t) => (
          <label key={t.valor} className="segmento">
            <input
              type="radio"
              name="tamanho-texto"
              value={t.valor}
              checked={current === t.valor}
              onChange={() => choose(t.valor)}
              className="sr-only"
            />
            <span style={{ fontSize: `${t.escala * 0.875}rem` }} aria-hidden="true" className="font-semibold">
              A
            </span>
            {t.rotulo}
          </label>
        ))}
      </div>
      <p className="suave mt-2 text-sm">Muda o texto e o espaçamento de todas as páginas neste navegador.</p>
    </fieldset>
  );
}
