import { vi } from 'vitest'

export function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })
}

/** An error in the backend's format (web/ApiExceptionHandler). */
export function problemResponse(status: number, title: string, detail: string): Response {
  return new Response(JSON.stringify({ status, title, detail }), {
    status,
    headers: { 'Content-Type': 'application/problem+json' },
  })
}

/** Replaces fetch for one test; setup.ts puts the real one back. The answer may depend on the URL. */
export function stubFetch(answer: (url: URL) => Response | Promise<Response>) {
  const fetchStub = vi.fn((input: string, init?: RequestInit) => {
    void init
    return Promise.resolve().then(() => answer(new URL(input, 'http://localhost')))
  })
  vi.stubGlobal('fetch', fetchStub)
  return fetchStub
}
