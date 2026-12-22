import { afterEach, expect, it, vi } from 'vitest'
import { applicationRequest, dueIn, empty, matches } from './applicationsApi'
import { ExpiredSession } from './identityApi'

afterEach(() => vi.unstubAllGlobals())

it('uses only explicit planned deadlines across calendar boundaries', () => {
  const item = { ...empty, deadline:'2028-03-01' }
  expect(dueIn(empty, '2028-02-28')).toBeNull()
  expect(dueIn(item,'2028-02-28')).toBe(2)
  expect(dueIn(item,'2028-03-02')).toBe(-1)
  expect(dueIn({...item,status:'APPLIED'},'2028-02-28')).toBeNull()
})

it('combines Turkish search, status and demo filters', () => {
  const item = { ...empty, company:'İzmir Demo', demo:true }
  expect(matches(item,'izmir','PLANNED','demo')).toBe(true)
  expect(matches(item,'izmir','OFFER','demo')).toBe(false)
  expect(matches(item,'izmir','','personal')).toBe(false)
})

it('sends only the explicit transition and version with CSRF', async () => {
  const fetch = vi.fn().mockResolvedValue(Response.json({version:3}))
  vi.stubGlobal('fetch',fetch)
  const csrf = crypto.randomUUID()
  const body = {version:2,status:'APPLIED'}
  await applicationRequest('/demo/status',{method:'PATCH',csrf,body})
  expect(fetch.mock.calls[0][1]).toMatchObject({cache:'no-store',method:'PATCH',headers:{'X-CSRF-TOKEN':csrf}})
  expect(JSON.parse(fetch.mock.calls[0][1].body)).toEqual(body)
})

it.each([401,403,409])('distinguishes expired sessions from conflicts (%i)',async status => {
  vi.stubGlobal('fetch',vi.fn().mockResolvedValue(new Response(null,{status})))
  await expect(applicationRequest('/demo')).rejects.toThrow(status===409 ? /başka bir sekmede/ : ExpiredSession)
})
