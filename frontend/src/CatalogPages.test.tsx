import { renderToStaticMarkup } from 'react-dom/server'
import { afterEach, expect, it, vi } from 'vitest'
import { DetailContent, SourceEntry } from './CatalogPages'
import { filterSources, MissingJob, readCatalog, returnLink, type Detail, type Entry } from './catalogApi'

const entry: Entry = {
  code: 'TEST', name: 'İstanbul Deneme', category: 'BANK', status: 'MANUAL_ONLY',
  officialUrl: 'https://example.invalid/careers', researchedAt: null,
}
const detail: Detail = {
  job: {
    id: 'test', title: 'Demo — Cloud Intern', company: 'Demo Studio', cityCode: '35', level: 'INTERN',
    workMode: 'HYBRID', employmentType: 'INTERNSHIP', skills: ['sql'], sourceCode: 'DEMO_JSON',
    lastSeenAt: '2026-12-01T12:00:00Z', firstPublishedAt: '2026-12-01T09:00:00Z', isDemo: true,
  },
  sources: [{ name: 'Demo', code: 'DEMO_JSON', lastSeenAt: '2026-12-01T12:00:00Z' }],
  description: null, requirements: null,
}

afterEach(() => vi.unstubAllGlobals())

it('combines category and Turkish institution search without changing the registry', () => {
  const data: Entry[] = [entry, { ...entry, name: 'Işık Deneme', category: 'TECHNOLOGY' }]
  expect(filterSources(data, 'ISTANBUL', '')).toEqual([entry])
  expect(filterSources(data, 'ışık', 'BANK')).toEqual([])
  expect(filterSources(data, 'deneme', 'TECHNOLOGY')).toEqual([data[1]])
})

it('uses safe new tabs and withholds unverified or unsafe links', () => {
  const html = renderToStaticMarkup(<SourceEntry entry={entry} />)
  expect(html).toContain('target="_blank" rel="noopener noreferrer"')
  expect(html).toContain('Yalnızca manuel erişim')
  expect(renderToStaticMarkup(<SourceEntry entry={{ ...entry, status: 'UNVERIFIED' }} />)).not.toContain('href=')
  expect(renderToStaticMarkup(<SourceEntry entry={{ ...entry, officialUrl: 'http://example.invalid' }} />)).not.toContain('href=')
})

it('shows supplied text as plain text without inventing deadlines or application links', () => {
  const html = renderToStaticMarkup(<DetailContent detail={detail} />)
  for (const text of ['Demo ilanı', 'Başvuru yapılamaz', 'İzmir', 'Hibrit', 'SQL', 'paylaşılmamış']) {
    expect(html).toContain(text)
  }
  expect(html).not.toMatch(/href=|Son başvuru/)
  const full = renderToStaticMarkup(<DetailContent detail={{ ...detail, description: '<test>', requirements: 'Demo requirement' }} />)
  expect(full).toContain('&lt;test&gt;')
  expect(full).toContain('Demo requirement')
})

it('preserves list filters and pagination and accepts only local return destinations', () => {
  expect(returnLink('?q=java&page=2&sort=TITLE')).toBe('/jobs?q=java&page=2&sort=TITLE')
  expect(returnLink('?from=dashboard')).toBe('/dashboard#recent')
  expect(returnLink('?from=https://example.invalid')).toMatch(/^\/jobs\?/)
})

it('distinguishes missing jobs and server failures', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValueOnce(new Response(null, { status: 404 }))
    .mockResolvedValueOnce(new Response(null, { status: 503 })))
  const signal = new AbortController().signal
  await expect(readCatalog('jobs/test', signal)).rejects.toBeInstanceOf(MissingJob)
  await expect(readCatalog('jobs/test', signal)).rejects.toThrow('Catalog unavailable')
})

it('links only to original Jobicy listings for real jobs', () => {
  const job = { ...detail.job, isDemo: false, sourceCode: 'JOBICY', cityCode: null,
    title: 'Developer', applyUrl: 'https://jobicy.com/jobs/123-example' }
  const html = renderToStaticMarkup(<DetailContent detail={{ ...detail, job }} />)
  expect(html).toContain(job.applyUrl)
  expect(html).toContain('noopener noreferrer')
  expect(html).not.toContain('kurgusaldır')
  job.applyUrl = 'https://jobicy.com.example.invalid/jobs/123-example'
  expect(renderToStaticMarkup(<DetailContent detail={{ ...detail, job }} />)).not.toContain(job.applyUrl)
})
