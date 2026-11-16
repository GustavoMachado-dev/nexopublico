import type { Route } from "./+types/account-export";
import { callAccount, requireUser } from "~/lib/account.server";

/** All of the account's personal data as JSON (LGPD, art. 18), as a download. Session required. */
export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await requireUser(request);
  const r = await callAccount<unknown>("/exportar", { sessao: token });
  if (!r.ok) return new Response("Não foi possível exportar agora. Tente de novo em instantes.", { status: 503, headers: { "Cache-Control": "no-store" } });
  return new Response(JSON.stringify(r.dados, null, 2), {
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Content-Disposition": 'attachment; filename="nexopublico-conta.json"',
      "Cache-Control": "private, no-store",
    },
  });
}
