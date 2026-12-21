/** A fetch Response with a JSON body and the gateway's request id header. */
export function jsonResponse(body: unknown, status = 200, requestId = 'req-1234567890'): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json', 'X-Request-Id': requestId },
  })
}
