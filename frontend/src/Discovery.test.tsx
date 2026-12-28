import { renderToStaticMarkup } from 'react-dom/server'
import { afterEach, expect, it, vi } from 'vitest'
import { JobCard, Pagination } from './Discovery'
import { parseFilters, queryString, searchJobs, updateFilters, type JobPage } from './jobsApi'

afterEach(() => vi.unstubAllGlobals())

const page: JobPage = {
  items: [{
    id: 'synthetic-id', title: 'Demo — Cloud Intern', company: 'Demo Studio', cityCode: '35',
    level: 'INTERN', employmentType: 'INTERNSHIP', workMode: 'HYBRID', skills: ['java', 'sql'],
    firstPublishedAt: '2026-12-01T09:00:00Z', lastSeenAt: '2026-12-01T12:00:00Z',
    sourceCode: 'DEMO_JSON', isDemo: true,
  }],
  page: 2, size: 6, totalItems: 13, totalPages: 3, hasNext: false,
}

it('round trips Turkish text, reserved characters, repeated skills and combined filters', () => {
  const filters = parseFilters('?cityCode=35&level=INTERN&employmentType=INTERNSHIP&workMode=HYBRID&skill=sql&skill=java&sort=TITLE&page=2')
  filters.q = 'İzmir & C++'
  expect(parseFilters(queryString(filters))).toEqual(filters)
  expect(queryString(parseFilters(''))).toBe('')
})

it('resets pagination for searches, sort changes and filters while retaining the other fields', () => {
  const filters = parseFilters('?q=java&cityCode=35&page=2')
  for (const change of [{ q: 'sql' }, { workMode: 'REMOTE' }, { sort: 'OLDEST' }]) {
    expect(updateFilters(filters, change)).toEqual({ ...filters, ...change, page: 0 })
  }
  expect(updateFilters(filters, { page: 1 })).toEqual({ ...filters, page: 1 })
})

it('requests the selected page, sort and filters and respects the server total', async () => {
  const fetch = vi.fn().mockResolvedValue(Response.json(page))
  vi.stubGlobal('fetch', fetch)
  const signal = new AbortController().signal
  const data = await searchJobs(parseFilters('?q=sql&cityCode=35&sort=TITLE&page=2'), signal)
  expect(fetch).toHaveBeenCalledWith('/api/v1/jobs?q=sql&cityCode=35&sort=TITLE&page=2&size=6',
    { signal, cache: 'no-store' })
  const html = renderToStaticMarkup(<Pagination data={data} change={() => {}} />)
  expect(html).toContain('Sayfa 3 / 3')
  expect(html).toMatch(/disabled="" aria-label="Sonraki sayfa"/)
})

it('labels synthetic cards and shows source, city and technology without application controls', () => {
  const html = renderToStaticMarkup(<JobCard job={page.items[0]} />)
  for (const text of ['Demo</span>', 'Demo JSON', 'İzmir', 'Cloud Intern', 'Java', 'SQL', 'Hibrit']) {
    expect(html).toContain(text)
  }
  expect(html).toContain('href="/jobs/synthetic-id"')
  expect(html).not.toContain('https://')
})

it.each([400, 503])('distinguishes invalid filters from outages (%i)', async status => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(null, { status })))
  await expect(searchJobs(parseFilters(''), new AbortController().signal))
    .rejects.toThrow(status === 400 ? 'Invalid filters' : 'Search unavailable')
})

it('rejects inconsistent metadata and non-demo records', async () => {
  for (const data of [{ ...page, totalPages: 7 }, { ...page, items: [{ ...page.items[0], isDemo: false }] }]) {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(Response.json(data)))
    await expect(searchJobs(parseFilters('?page=2'), new AbortController().signal)).rejects.toThrow('Invalid search response')
  }
})

it.each(['?page=1e2', '?size=0x10', '?page=1&page=2', '?size=', '?size=51', '?page=2147483648'])(
  'rejects malformed or out-of-range pagination before a network request (%s)', async search => {
    const fetch = vi.fn()
    vi.stubGlobal('fetch', fetch)
    await expect(searchJobs(parseFilters(search), new AbortController().signal)).rejects.toThrow(RangeError)
    expect(fetch).not.toHaveBeenCalled()
  })

it('keeps real catalog filters in links and shows source and eligibility without inventing a city', async () => {
  const filters = parseFilters('?view=REAL&eligibility=UNCONFIRMED&source=JOBICY&page=2')
  expect(parseFilters(queryString(filters))).toEqual(filters)
  const job = { ...page.items[0], title: 'Developer', company: 'Example', cityCode: null,
    sourceCode: 'JOBICY', isDemo: false, eligibility: 'UNCONFIRMED' as const, workMode: 'REMOTE' as const }
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(Response.json({ ...page, items: [job] })))
  const data = await searchJobs(filters, new AbortController().signal)
  const html = renderToStaticMarkup(<JobCard job={data.items[0]} search={'?' + queryString(filters)} />)
  expect(html).toContain('Türkiye teyitsiz')
  expect(html).toContain('Jobicy')
  expect(html).toContain('view=REAL')
  expect(html).not.toContain('Şehir belirtilmemiş')
})
