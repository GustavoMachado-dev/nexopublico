/**
 * Account profile. It is also the mandatory step for accounts without a profile or without acceptance of the current
 * terms: the account area and sign-in lead here, and after saving the person continues to where they were going
 * (?volta=).
 *
 * @module ~/routes/account/profile
 * @layer presentation
 * @route /conta/perfil
 */
import { Form, redirect, useRouteLoaderData, useSearchParams } from "react-router";
import type { Route } from "./+types/profile";
import type { loader as accountLoader } from "./layout";
import { SubmitButton, AcceptanceField, ProfileFields, AccountMessage, useErrorFocus } from "~/components/account";
import { PageMeta } from "~/components/sharing";
import { Section } from "~/components/ui";
import {
  field,
  callAccount,
  problemError,
  requireSameOrigin,
  requireUser,
  readForm,
  formProfile,
  safeReturnTo,
  type FormError,
} from "~/lib/account.server";
import { incompleteAccount, type AccountProfile } from "~/types/account";

type ActionReply = { notice?: string; profile?: Partial<AccountProfile> } & Partial<FormError>;

export async function loader({ request }: Route.LoaderArgs) {
  await requireUser(request);
  return null;
}

export async function action({ request }: Route.ActionArgs): Promise<ActionReply | Response> {
  requireSameOrigin(request);
  const { user, token } = await requireUser(request);
  const f = await readForm(request);
  const profile = formProfile(f);
  const r = await callAccount("/perfil", { sessao: token, ...profile, aceite: field(f, "aceite") === "sim" });
  if (!r.ok) return { ...problemError(r.problem), profile: { ...profile, nascimento: profile.nascimento ?? undefined } };
  if (incompleteAccount(user)) return redirect(safeReturnTo(new URL(request.url).searchParams.get("volta")));
  return { notice: "Perfil atualizado." };
}

export default function Profile({ actionData }: Route.ComponentProps) {
  const user = useRouteLoaderData<typeof accountLoader>("routes/account/layout")?.user;
  const [search] = useSearchParams();
  const r = actionData as ActionReply | undefined;
  const errors: Record<string, string> = r?.field && r.error ? { [r.field]: r.error } : {};
  const incomplete = user ? incompleteAccount(user) : false;
  const form = useErrorFocus(r, !!r?.error);

  return (
    <>
      <PageMeta title="Perfil" index={false} />
      {incomplete && !r && (
        <AccountMessage tone="warning">
          {user?.perfil ? "Os Termos de uso e a Política de privacidade foram atualizados." : "Complete o perfil para continuar."}
        </AccountMessage>
      )}
      {r?.notice && <AccountMessage tone="warning">{r.notice}</AccountMessage>}
      {r?.error && !r.field && <AccountMessage tone="error">{r.error}</AccountMessage>}
      <Section title="Perfil">
        {/* key: after saving, the fields reset to the stored values. */}
        <Form
          method="post"
          action={`/conta/perfil${search.size ? `?${search}` : ""}`}
          className="flex max-w-2xl flex-col gap-5"
          key={JSON.stringify(user?.perfil)}
          ref={form}
        >
          <ProfileFields values={r?.profile ?? user?.perfil ?? undefined} errors={errors} />
          {user?.aceitePendente && <AcceptanceField error={errors.aceite} />}
          <div>
            <SubmitButton>{incomplete ? "Continuar" : "Salvar"}</SubmitButton>
          </div>
        </Form>
      </Section>
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
