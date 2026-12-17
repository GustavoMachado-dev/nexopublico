/**
 * Bounded request body reading: the body is read in chunks and dropped at the limit, so an oversized POST never
 * sits whole in memory, even without Content-Length.
 *
 * @module ~/infra/http/body.server
 * @layer infra
 */

/** The request body, or null when it passes `limit` bytes (by Content-Length or by what was actually read). */
export async function readLimited(request: Request, limit: number): Promise<Uint8Array<ArrayBuffer> | null> {
  if (Number(request.headers.get("Content-Length") ?? 0) > limit) return null;
  const chunks: Uint8Array[] = [];
  let size = 0;
  const reader = request.body?.getReader();
  while (reader) {
    const { done, value } = await reader.read();
    if (done) break;
    size += value.byteLength;
    if (size > limit) {
      await reader.cancel();
      return null;
    }
    chunks.push(value);
  }
  const body = new Uint8Array(size);
  let offset = 0;
  for (const chunk of chunks) {
    body.set(chunk, offset);
    offset += chunk.byteLength;
  }
  return body;
}
