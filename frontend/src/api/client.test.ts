import { describe, expect, it } from 'vitest'

import { jsonResponse, problemResponse, stubFetch } from '../test/fakeApi.ts'
import { ApiError, BackendUnreachableError, getJson } from './client.ts'

const load = (signal?: AbortSignal) => getJson('/api/summary', { month: '2026-02' }, signal)

describe('getJson', () => {
  it('sends the parameters and returns the JSON', async () => {
    const fetchStub = stubFetch(() => jsonResponse({ income: 12.5 }))

    await expect(load()).resolves.toEqual({ income: 12.5 })
    expect(fetchStub.mock.calls[0]?.[0]).toBe('/api/summary?month=2026-02')
  })

  it('turns Problem Details into an ApiError with status, title and detail', async () => {
    stubFetch(() => problemResponse(404, 'Account not found', 'There is no account with id 99.'))

    const error = await load().catch((reason: unknown) => reason)

    expect(error).toBeInstanceOf(ApiError)
    expect(error).toMatchObject({
      status: 404,
      title: 'Account not found',
      message: 'There is no account with id 99.',
    })
  })

  it('names the status when an error has no Problem Details', async () => {
    stubFetch(() => new Response('<h1>Oops</h1>', { status: 500 }))

    await expect(load()).rejects.toMatchObject({
      status: 500,
      title: 'The backend reported an error',
      message: "Status 500. The backend's log has the details.",
    })
  })

  it.each([502, 503, 504])('reads a %d from the proxy as "backend not running"', async (status) => {
    stubFetch(() => new Response('', { status }))

    await expect(load()).rejects.toBeInstanceOf(BackendUnreachableError)
  })

  it('reads a failed connection as "backend not running"', async () => {
    stubFetch(() => {
      throw new TypeError('Failed to fetch')
    })

    await expect(load()).rejects.toBeInstanceOf(BackendUnreachableError)
  })

  it('passes a cancelled request on as it is', async () => {
    const controller = new AbortController()
    controller.abort()
    stubFetch(() => {
      throw controller.signal.reason
    })

    await expect(load(controller.signal)).rejects.toMatchObject({ name: 'AbortError' })
  })
})
