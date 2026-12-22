import { renderToStaticMarkup } from 'react-dom/server'
import { afterEach, expect, it, vi } from 'vitest'
import { DashboardContent } from './Dashboard'
import { fetchOverview, type Overview } from './dashboardApi'

const empty: Overview = { openJobs: 0, cities: 0, internships: 0, sources: [], recentJobs: [] }
afterEach(() => vi.unstubAllGlobals())

it('requests a fresh read-only snapshot and renders an empty catalog', async () => {
  const fetch = vi.fn().mockResolvedValue(Response.json(empty))
  vi.stubGlobal('fetch', fetch)
  const signal = new AbortController().signal
  const data = await fetchOverview(signal)
  expect(fetch).toHaveBeenCalledWith('/api/v1/dashboard', { signal, cache: 'no-store' })
  expect(renderToStaticMarkup(<DashboardContent data={data} />)).toContain('Henüz açık demo ilanı yok')
})

it('shows backend counts, demo attribution and permission status without application links', () => {
  const data: Overview = {
    openJobs: 12, internships: 4, cities: 2,
    sources: [{ code: 'JOOBLE_TR', name: 'Jooble Türkiye', isDemo: false,
      available: false, status: 'PERMISSION_REQUIRED', lastSuccessAt: null }],
    recentJobs: [{ id: 'test', isDemo: true, sourceCode: 'DEMO_JSON', title: 'Demo — Test Intern',
      company: 'Demo Studio', cityCode: '35', level: 'INTERN', workMode: 'HYBRID',
      lastSeenAt: '2026-12-01T12:00:00Z', firstPublishedAt: '2026-12-01T11:00:00Z' }],
  }
  const html = renderToStaticMarkup(<DashboardContent data={data} />)
  for (const text of ['<dd>12</dd>', 'Test Intern', 'Demo JSON', 'İzmir', 'Hibrit', 'Kapalı', 'izin gerekiyor']) {
    expect(html).toContain(text)
  }
  expect(html).toContain('href="/jobs/test?from=dashboard"')
  expect(html).not.toContain('https://')
})

it.each([new Response(null, { status: 503 }), Response.json({}), Response.json({
  ...empty, recentJobs: [{ isDemo: false }],
})])('rejects unavailable or invalid snapshots', async response => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(response))
  await expect(fetchOverview(new AbortController().signal)).rejects.toThrow()
})

it('separates live and demo counts', () => {
  const html = renderToStaticMarkup(<DashboardContent data={{ ...empty, liveEnabled:true,
    realJobs: 3, demoJobs: 5, openJobs: 8 }} />)
  expect(html).toContain('Gerçek ilan</dt><dd>3')
  expect(html).toContain('Demo ilanı</dt><dd>5')
})
