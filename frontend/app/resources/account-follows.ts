/**
 * Keys of the items the signed-in person follows, for the follow buttons on pages cached in the browser (the state
 * is personal and cannot go into that cache).
 *
 * @module ~/resources/account-follows
 * @layer presentation
 * @route /conta/seguimentos
 */
import type { Route } from "./+types/account-follows";
import { callAccount, requireAccounts, sessionToken, requestUser } from "~/lib/account.server";
import type { Following } from "~/types/account";

/**
 * Items followed by the session's account, as "TIPO:alvo", for the FollowButton on pages that keep their data in the
 * browser (clientLoader with cache) and therefore cannot bring that state in the loader. Without a session, `chaves`
 * is null.
 */
export async function loader({ request }: Route.LoaderArgs) {
  requireAccounts();
  const token = sessionToken(request);
  let keys: string[] | null = null;
  if (token && (await requestUser(request))) {
    const r = await callAccount<Following>("/seguimentos", { sessao: token }).catch(() => null);
    if (r?.ok) keys = r.data.itens.map((i) => `${i.tipo}:${i.alvo}`);
  }
  return Response.json({ chaves: keys }, { headers: { "Cache-Control": "private, no-store" } });
}
