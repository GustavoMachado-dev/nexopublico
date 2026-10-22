import type { Route } from "./+types/conta-exportar";
import { chamarConta, exigirUsuario } from "~/lib/conta.server";

/** Todos os dados pessoais da conta em JSON (LGPD, art. 18), como download. Só com sessão. */
export async function loader({ request }: Route.LoaderArgs) {
  const { token } = await exigirUsuario(request);
  const r = await chamarConta<unknown>("/exportar", { sessao: token });
  if (!r.ok) return new Response("Não foi possível exportar agora. Tente de novo em instantes.", { status: 503, headers: { "Cache-Control": "no-store" } });
  return new Response(JSON.stringify(r.dados, null, 2), {
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Content-Disposition": 'attachment; filename="nexopublico-conta.json"',
      "Cache-Control": "private, no-store",
    },
  });
}
