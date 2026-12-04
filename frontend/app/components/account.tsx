/**
 * Building blocks of the account screens: the access card with the brand panel, form fields, messages, the follow
 * button and the text size choice. Forms are `<Form method="post">` and work without JavaScript: the action answers
 * with the next step or the error, and the page renders again.
 *
 * @module ~/components/account
 * @layer presentation
 */
import { useEffect, useState, type InputHTMLAttributes, type ReactNode } from "react";
import { Form, Link, useFetcher, useLocation, useNavigation, useRouteLoaderData } from "react-router";
import type { loader as rootLoader } from "~/root";
import { TEXT_SIZE_KEY, rootSource, TEXT_SIZES, type TextSize } from "~/lib/display";
import { maxBirth, PROFILES, STATES } from "~/lib/profile";
import type { AccountProfile, FollowTargetType } from "~/types/account";
import { SingleSelect } from "./controls";
import { IconAlert, IconKey, IconInfo, IconBell } from "./icons";

/** Minimum password length, the same as `PasswordPolicy` in the backend. */
export const MIN_PASSWORD = 10;
/** Maximum password length, the same as `PasswordPolicy` in the backend. */
export const MAX_PASSWORD = 128;

interface AccountCardProps {
  title: string;
  description?: ReactNode;
  children: ReactNode;
  footer?: ReactNode;
  wide?: boolean;
  steps?: { titles: string[]; current: number };
  panel?: boolean;
}

/**
 * Access screens (sign in, registration, password recovery). With `panel`, two halves of the grid (6 + 6): on the
 * left, the brand panel with what the account offers; on the right, the form. On mobile, the form comes first.
 */
export function AccountCard({ title, description, children, footer, wide = false, steps, panel = false }: AccountCardProps) {
  const formElement = (
    <div className="flex flex-col justify-center p-6 sm:p-9">
      {steps && <Steps {...steps} />}
      <h1 className="text-2xl font-semibold tracking-tight">{title}</h1>
      {description && <div className="muted mt-3 text-sm text-pretty">{description}</div>}
      <div className="mt-6">{children}</div>
      {footer && <div className="muted mt-6 space-y-1 border-t border-slate-200 pt-6 text-sm dark:border-slate-700">{footer}</div>}
    </div>
  );

  if (!panel) {
    return (
      <div className={`mx-auto py-6 ${wide ? "max-w-2xl" : "max-w-md"}`}>
        <div className="card">{formElement}</div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-5xl py-6">
      <div className="card grid overflow-hidden lg:grid-cols-2">
        <div className="lg:order-2">{formElement}</div>
        <AccountPanel />
      </div>
    </div>
  );
}

/** What the account offers, on the brand green. The site's data is open: the account only adds conveniences. */
function AccountPanel() {
  const items = [
    {
      Icon: IconBell,
      title: "Seguir e acompanhar",
      text: "Deputados, proposições e temas: as novidades aparecem em Itens seguidos, na sua conta.",
    },
    {
      Icon: IconKey,
      title: "Chave de API pessoal",
      text: "Para usar a API do NexoPúblico em seus próprios programas.",
    },
  ];

  return (
    <aside className="relative flex flex-col gap-6 overflow-hidden bg-linear-to-br from-brand-800 to-brand-950 p-6 text-white sm:p-9 lg:order-1">
      {/* Yellow strip at the top, like the one in the logo. */}
      <span className="absolute inset-x-0 top-0 h-1 bg-gold-400" aria-hidden="true" />
      <div className="flex items-center gap-3">
        <img src="/marca/emblema.webp" alt="" width={44} height={44} className="size-11 rounded-lg bg-white/95 p-1" />
        <span className="text-xl font-extrabold tracking-tight">
          Nexo<span className="text-gold-300">Público</span>
        </span>
      </div>
      <p className="text-lg font-medium text-pretty text-brand-50">Gastos, votos e projetos da Câmara, com a fonte de cada número.</p>
      <ul className="flex flex-col gap-6">
        {items.map(({ Icon, title, text }) => (
          <li key={title} className="flex gap-3">
            <span className="flex size-9 shrink-0 items-center justify-center rounded-lg bg-white/10 text-gold-300">
              <Icon className="size-5" />
            </span>
            <span className="flex flex-col gap-0.5">
              <span className="font-semibold">{title}</span>
              <span className="text-sm text-brand-100">{text}</span>
            </span>
          </li>
        ))}
      </ul>
      <p className="mt-auto border-t border-white/15 pt-6 text-sm text-brand-100">Todos os dados do site continuam abertos sem conta.</p>
    </aside>
  );
}

/** A field's error: shown below it, in red, and marks the field as invalid. */
type FieldError = { error?: string | null };

const INVALID_CLASS = "border-red-400 dark:border-red-700";

interface LabelProps {
  id: string;
  text: string;
  help?: ReactNode;
  error?: string | null;
}

function Label({ id, text, help, error }: LabelProps) {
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
        <p id={`${id}-ajuda`} className="muted order-last text-xs">
          {help}
        </p>
      )}
    </>
  );
}

function describedBy(id: string, help: ReactNode, error?: string | null) {
  return [error && `${id}-erro`, help && `${id}-ajuda`].filter(Boolean).join(" ") || undefined;
}

interface StepsProps {
  titles: string[];
  current: number;
}

/** Steps of a flow (registration): numbers with the title, the current one highlighted. */
function Steps({ titles, current }: StepsProps) {
  return (
    <ol className="mb-3 flex flex-wrap items-center gap-x-3 gap-y-1 text-sm" aria-label="Etapas">
      {titles.map((t, i) => (
        <li key={t} className="flex items-center gap-2" aria-current={i === current ? "step" : undefined}>
          <span
            className={`grid size-6 place-items-center rounded-full text-xs font-semibold ${
              i === current
                ? "bg-accent-700 text-white dark:bg-accent-500 dark:text-slate-950"
                : i < current
                  ? "bg-accent-100 text-accent-800 dark:bg-accent-900 dark:text-accent-100"
                  : "bg-slate-200 text-slate-600 dark:bg-slate-800 dark:text-slate-400"
            }`}
          >
            {i + 1}
          </span>
          <span className={i === current ? "font-medium" : "muted"}>{t}</span>
          {i < titles.length - 1 && (
            <span aria-hidden="true" className="muted">
              ›
            </span>
          )}
        </li>
      ))}
    </ol>
  );
}

interface AccountFieldProps extends FieldError, InputHTMLAttributes<HTMLInputElement> {
  label: string;
  help?: ReactNode;
}

/** Labeled input of the account forms, with help text and the error the backend reported for the field. */
export function AccountField({ label, help, error, ...input }: AccountFieldProps) {
  const id = `campo-${input.name}`;

  return (
    <div className="flex flex-col gap-1">
      <Label id={id} text={label} help={help} error={error} />
      <input
        id={id}
        {...input}
        className={`${input.className ?? "field w-full"} ${error ? INVALID_CLASS : ""}`}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(id, help, error)}
      />
    </div>
  );
}

interface PasswordFieldProps extends FieldError {
  name?: string;
  label?: string;
  newOne?: boolean;
  help?: ReactNode;
}

/** Password input: current or new password (`newOne`), with the backend's length limits. */
export function PasswordField({ name = "senha", label = "Senha", newOne = false, help, error }: PasswordFieldProps) {
  return (
    <AccountField
      error={error}
      label={label}
      name={name}
      type="password"
      required
      maxLength={MAX_PASSWORD}
      minLength={newOne ? MIN_PASSWORD : undefined}
      autoComplete={newOne ? "new-password" : "current-password"}
      help={help}
    />
  );
}

interface EmailFieldProps extends FieldError {
  name?: string;
  label?: string;
  value?: string;
  help?: ReactNode;
}

/** E-mail input of the account forms. */
export function EmailField({ name = "email", label = "E-mail", value, error, help }: EmailFieldProps) {
  return (
    <AccountField
      label={label}
      name={name}
      type="email"
      required
      maxLength={254}
      autoComplete="email"
      defaultValue={value}
      error={error}
      help={help}
    />
  );
}

interface ProfileFieldsProps {
  values?: Partial<AccountProfile>;
  errors?: Record<string, string>;
}

/**
 * Full name, date of birth, state (UF) and usage profile: on registration and in the Perfil tab. `errors` comes from
 * the field the backend flagged (`nome`, `nascimento`, `uf`, `perfil`).
 */
export function ProfileFields({ values, errors = {} }: ProfileFieldsProps) {
  const today = useRouteLoaderData<typeof rootLoader>("root")?.today;

  return (
    <div className="flex flex-col gap-4">
      <AccountField label="Nome completo" name="nome" required maxLength={120} autoComplete="name" defaultValue={values?.nome} error={errors.nome} />
      <div className="grid gap-4 sm:grid-cols-2">
        <AccountField
          label="Data de nascimento"
          name="nascimento"
          type="date"
          required
          min="1900-01-01"
          max={today ? maxBirth(today) : undefined}
          autoComplete="bday"
          defaultValue={values?.nascimento}
          error={errors.nascimento}
        />
        <div className="flex flex-col gap-1">
          <SingleSelect
            name="uf"
            label="UF de residência"
            all="Selecione"
            required
            value={values?.uf ?? ""}
            options={STATES.map((u) => ({ value: u.acronym, text: u.name, detail: u.acronym }))}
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
              key={p.value}
              className="flex cursor-pointer items-center gap-2.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm hover:border-accent-400 has-checked:border-accent-600 has-checked:bg-accent-50 dark:border-slate-700 dark:bg-slate-900 dark:has-checked:border-accent-400 dark:has-checked:bg-accent-950/60"
            >
              <input type="radio" name="perfil" value={p.value} required defaultChecked={values?.perfil === p.value} className="accent-accent-700" />
              <span className="font-medium">{p.title}</span>
            </label>
          ))}
        </div>
      </fieldset>
    </div>
  );
}

/** 6-digit code sent by e-mail (autocomplete one-time-code: the phone can suggest it). */
export function CodeField() {
  return (
    <AccountField
      label="Código de verificação"
      name="codigo"
      required
      inputMode="numeric"
      pattern="[0-9]{6}"
      maxLength={6}
      autoComplete="one-time-code"
      className="field w-full font-mono tracking-[0.3em]"
    />
  );
}

interface AccountMessageProps {
  tone: "error" | "warning";
  children: ReactNode;
}

/** Error or warning shown above an account form. */
export function AccountMessage({ tone, children }: AccountMessageProps) {
  const error = tone === "error";

  return (
    <div
      role={error ? "alert" : "status"}
      className={`flex items-start gap-2 rounded-lg border px-3 py-2 text-sm ${
        error
          ? "border-red-200 bg-red-50 text-red-800 dark:border-red-900 dark:bg-red-950/50 dark:text-red-200"
          : "border-accent-200 bg-accent-50 text-accent-900 dark:border-accent-900 dark:bg-accent-950/50 dark:text-accent-100"
      }`}
    >
      {error ? <IconAlert className="mt-0.5" /> : <IconInfo className="mt-0.5" />}
      <span>{children}</span>
    </div>
  );
}

interface SubmitButtonProps {
  children: ReactNode;
  danger?: boolean;
  name?: string;
  value?: string;
}

/** Submit button; disabled while the form is being submitted (with JavaScript). */
export function SubmitButton({ children, danger = false, name, value }: SubmitButtonProps) {
  const sending = useNavigation().state === "submitting";

  return (
    <button
      type="submit"
      name={name}
      value={value}
      disabled={sending}
      className={
        danger
          ? "btn border-red-300 text-red-700 hover:bg-red-50 dark:border-red-900 dark:text-red-300 dark:hover:bg-red-950"
          : "btn-primary disabled:opacity-60"
      }
    >
      {children}
    </button>
  );
}

/** Acceptance of the Termos de uso and the Política de privacidade (they open in another tab, so the form is kept). */
export function AcceptanceField({ error }: FieldError) {
  return (
    <div className="flex flex-col gap-1">
      <label className="flex items-start gap-2.5 text-sm">
        <input type="checkbox" name="aceite" value="sim" required className="mt-0.5 accent-accent-700" aria-invalid={error ? true : undefined} />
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

interface FollowButtonProps {
  kind: FollowTargetType;
  target?: string | number;
  following?: boolean | null;
  description: string;
  principal?: boolean;
}

/**
 * Follows an item to see its news on the following page. Not shown when accounts are disabled.
 *
 * following: state from the loader (isFollowing), or null without a session, in which case the click goes to /entrar
 * and comes back. Omitted on pages cached in the browser: the state comes from /conta/seguimentos, in a query shared
 * by all buttons on the page and re-run after each submission.
 *
 * principal: the page's main action (filled button even before following).
 */
export function FollowButton({ kind, target = "", following, description, principal = false }: FollowButtonProps) {
  const root = useRouteLoaderData<typeof rootLoader>("root");
  const { pathname, search } = useLocation();
  const sending = useNavigation().formAction === "/seguir";
  const query = useFetcher<{ chaves: string[] | null }>({ key: "seguimentos" });
  const runQuery = following === undefined && root?.accounts && root.user != null;

  useEffect(() => {
    if (runQuery && query.state === "idle" && !query.data) query.load("/conta/seguimentos");
  }, [runQuery, query]);

  if (!root?.accounts) return null;
  if (following === undefined) following = root.user ? (query.data?.chaves?.includes(`${kind}:${target}`) ?? false) : null;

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
        title={following ? "Deixar de seguir este item" : description}
        className={`${following || principal ? "btn-primary" : "btn"} disabled:opacity-60`}
      >
        <IconBell className={following ? "fill-current" : undefined} />
        {following ? "Seguindo" : "Seguir"}
      </button>
    </Form>
  );
}

/**
 * Text size (lib/display.ts). Applies immediately, without reloading, and is saved in the browser. Depends on
 * JavaScript, like the theme toggle.
 */
export function TextSizeChoice() {
  const [current, setCurrent] = useState<TextSize>("padrao");

  useEffect(() => {
    try {
      const saved = localStorage.getItem(TEXT_SIZE_KEY);
      if (TEXT_SIZES.some((t) => t.value === saved)) setCurrent(saved as TextSize);
    } catch {
      // No localStorage (private mode): the default stays.
    }
  }, []);

  function choose(value: TextSize) {
    setCurrent(value);
    document.documentElement.style.fontSize = rootSource(value);
    try {
      if (value === "padrao") localStorage.removeItem(TEXT_SIZE_KEY);
      else localStorage.setItem(TEXT_SIZE_KEY, value);
    } catch {
      // No localStorage (private mode): applies to this page only.
    }
  }

  return (
    <fieldset>
      <legend className="label mb-2">Tamanho do texto</legend>
      <div className="segment-track max-w-xl">
        {TEXT_SIZES.map((t) => (
          <label key={t.value} className="segment">
            <input
              type="radio"
              name="tamanho-texto"
              value={t.value}
              checked={current === t.value}
              onChange={() => choose(t.value)}
              className="sr-only"
            />
            <span style={{ fontSize: `${t.scale * 0.875}rem` }} aria-hidden="true" className="font-semibold">
              A
            </span>
            {t.label}
          </label>
        ))}
      </div>
      <p className="muted mt-2 text-sm">Muda o texto e o espaçamento de todas as páginas neste navegador.</p>
    </fieldset>
  );
}
