/** The backend answered with an error. Title and detail come from its Problem Details body. */
export class ApiError extends Error {
  readonly status: number
  readonly title: string

  constructor(status: number, title: string, detail: string) {
    super(detail)
    this.name = 'ApiError'
    this.status = status
    this.title = title
  }
}

/** No answer from the backend at all: Spring Boot (or the dev server in front of it) isn't running. */
export class BackendUnreachableError extends Error {
  constructor(options?: ErrorOptions) {
    super('The backend did not answer.', options)
    this.name = 'BackendUnreachableError'
  }
}

/** What the Vite proxy (or any other gateway) answers when the backend behind it is down. */
const GATEWAY_ERRORS = [502, 503, 504]

/**
 * GET with query parameters, JSON back. The only place in the app that calls fetch.
 * T is trusted, not checked at runtime: the types in expenses.ts must match the backend's records.
 */
export async function getJson<T>(path: string, params: Record<string, string>, signal?: AbortSignal): Promise<T> {
  let response: Response
  try {
    response = await fetch(`${path}?${new URLSearchParams(params).toString()}`, { signal })
  } catch (cause) {
    // A cancelled request is not a backend problem.
    if (signal?.aborted) throw cause
    throw new BackendUnreachableError({ cause })
  }
  if (GATEWAY_ERRORS.includes(response.status)) throw new BackendUnreachableError()
  if (!response.ok) throw await toApiError(response)
  return (await response.json()) as T
}

async function toApiError(response: Response): Promise<ApiError> {
  const body: unknown = await response.json().catch(() => null)
  return new ApiError(
    response.status,
    textField(body, 'title') ?? 'The backend reported an error',
    // An unexpected 500 has no detail; its cause is only in the backend's log.
    textField(body, 'detail') ?? `Status ${response.status}. The backend's log has the details.`,
  )
}

function textField(body: unknown, name: string): string | undefined {
  if (typeof body !== 'object' || body === null) return undefined
  const value = (body as Record<string, unknown>)[name]
  return typeof value === 'string' && value !== '' ? value : undefined
}
