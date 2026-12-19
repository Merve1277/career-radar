import { afterEach, describe, expect, it, vi } from 'vitest'
import { checkBackend } from './health'

afterEach(() => vi.unstubAllGlobals())

describe('checkBackend', () => {
  it('returns ready for the readiness response', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{"status":"UP"}')))
    expect(await checkBackend()).toBe('ready')
  })

  it('returns unavailable for a 503 response', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{"status":"DOWN"}', { status: 503 })))
    expect(await checkBackend()).toBe('unavailable')
  })

  it('returns unavailable for an invalid response', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{"status":"DOWN"}')))
    expect(await checkBackend()).toBe('unavailable')
  })

  it('returns unavailable when the network fails', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new Error('network unavailable')))
    expect(await checkBackend()).toBe('unavailable')
  })
})
