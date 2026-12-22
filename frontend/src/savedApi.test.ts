import { afterEach, expect, it, vi } from 'vitest'
import { ExpiredSession } from './identityApi'
import { listSaved, savedIds, UnavailableJob, updateSaved } from './savedApi'
import { returnLink } from './catalogApi'

afterEach(() => vi.unstubAllGlobals())

it('sends CSRF and no account identifier on both writes', async () => {
  const fetch = vi.fn().mockResolvedValue(new Response(null, { status: 204 }))
  vi.stubGlobal('fetch', fetch)
  const csrf = crypto.randomUUID()
  await updateSaved('demo', true, csrf)
  await updateSaved('demo', false, csrf)
  for (const [i, method] of ['PUT', 'DELETE'].entries()) {
    expect(fetch.mock.calls[i][0]).toBe('/api/v1/me/saved-jobs/demo')
    expect(fetch.mock.calls[i][1]).toMatchObject({ method, headers: { 'X-CSRF-TOKEN': csrf }, cache: 'no-store' })
    expect(fetch.mock.calls[i][1]).not.toHaveProperty('body')
  }
})

it('loads status in one request and preserves saved sorting on return', async () => {
  const fetch = vi.fn().mockResolvedValueOnce(Response.json(['a']))
    .mockResolvedValueOnce(Response.json({ items: [], page: 2, totalItems: 0, totalPages: 0 }))
  vi.stubGlobal('fetch', fetch)
  const signal = new AbortController().signal
  expect(await savedIds('a,b', signal)).toEqual(['a'])
  await listSaved(2, 'OLDEST', signal)
  expect(fetch.mock.calls[1][0]).toBe('/api/v1/me/saved-jobs?page=2&size=8&sort=OLDEST')
  expect(returnLink('?from=saved&page=2&sort=OLDEST')).toBe('/saved-jobs?page=2&sort=OLDEST')
})

it.each([401, 403, 404, 503])('handles write failure %i', async status => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(null, {status})))
  await expect(updateSaved('demo', true, crypto.randomUUID())).rejects.toThrow(
    status === 404 ? UnavailableJob : status === 503 ? Error : ExpiredSession)
})
