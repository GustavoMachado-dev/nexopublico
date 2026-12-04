/**
 * Context of the request being served, available to any code it runs (loaders, the backend gateway, the logger)
 * without passing it as a parameter: AsyncLocalStorage follows the request through every await.
 *
 * It carries the request id, the correlation key between the logs of the proxy, this server and the backend. The id
 * comes from the reverse proxy (Caddy writes X-Request-Id on every request, overwriting what the client sent) or is
 * created here; it goes back in the response and in every call to the backend.
 *
 * @module ~/infra/request-context.server
 * @layer infra
 */
import { AsyncLocalStorage } from "node:async_hooks";
import { randomUUID } from "node:crypto";
import { singleton } from "~/core/singleton";

/** Header that carries the request id between the proxy, this server and the backend. */
export const REQUEST_ID_HEADER = "X-Request-Id";

/** What the proxy may send: letters, digits, dot, dash and underscore. Anything else is replaced by a new id. */
const VALID_ID = /^[A-Za-z0-9._-]{8,64}$/;

/** What the ambient context of a request holds. */
export type RequestContext = { readonly requestId: string };

const storage = singleton("request-context", () => new AsyncLocalStorage<RequestContext>());

/** Id of the request being served; undefined outside a request (startup, timers). */
export function currentRequestId(): string | undefined {
  return storage.getStore()?.requestId;
}

/** Root middleware: runs the rest of the request inside its context and returns the id in the response. */
export async function withRequestContext(request: Request, next: () => Promise<Response>): Promise<Response> {
  const incoming = request.headers.get(REQUEST_ID_HEADER);
  const requestId = incoming && VALID_ID.test(incoming) ? incoming : randomUUID();
  const reply = await storage.run({ requestId }, next);
  reply.headers.set(REQUEST_ID_HEADER, requestId);
  return reply;
}
