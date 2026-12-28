import { afterEach, expect, it, vi } from 'vitest'
import { renderToStaticMarkup } from 'react-dom/server'
import { SyncSummary } from './Notifications'
import { inbox, markRead, setPreference, type Sync } from './monitoringApi'

afterEach(()=>vi.unstubAllGlobals())
const sync: Sync = { enabled:false, lastSuccess:'2026-12-23T00:01:00Z', nextRun:null,
  freshness:'STALE', lastStatus:'SUCCESS', discovered:0, updated:1, active:3, closed:1, unknown:2 }

it('separates stale data, closed records and an inactive schedule', () => {
  const html = renderToStaticMarkup(<SyncSummary data={sync} />)
  expect(html).toContain('Kontrol gecikti')
  expect(html).toContain('Otomatik izleme kapalı')
  expect(html).toContain('3 aktif · 1 kapalı · 2 belirsiz')
})

it('does not invent a next time or discoveries after failure', () => {
  const html = renderToStaticMarkup(<SyncSummary data={{...sync,enabled:true,lastStatus:'FAILED'}} />)
  expect(html).toContain('Son deneme başarısız')
  expect(html).not.toContain('Son kontrolde')
})

it('uses CSRF on both operations with no account selector', async () => {
  const fetch = vi.fn().mockImplementation(async()=>new Response(null,{status:204}))
  vi.stubGlobal('fetch', fetch)
  const csrf = crypto.randomUUID()
  await markRead('abc',csrf)
  await setPreference(true,csrf)
  expect(fetch.mock.calls.map(c=>c[0])).toEqual(['/api/v1/me/notifications/abc/read','/api/v1/me/notifications/preferences'])
  for (const [,options] of fetch.mock.calls) expect(options.headers['X-CSRF-TOKEN']).toBe(csrf)
  expect(fetch.mock.calls[1][1].body).toBe('{"enabled":true}')
})

it('handles a lost session and requests only the requested page',async()=>{
  const fetch = vi.fn().mockResolvedValue(new Response(null,{status:401}))
  vi.stubGlobal('fetch',fetch)
  await expect(inbox(2,new AbortController().signal)).rejects.toThrow('401')
  expect(fetch.mock.calls[0][0]).toBe('/api/v1/me/notifications?page=2')
})
