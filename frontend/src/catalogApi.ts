import type { Job } from './jobsApi'
import { validOrigin, type Source } from './dashboardApi'

export interface Detail {
  job: Job
  description: string | null
  requirements: string | null
  sources: { code: string, name: string, lastSeenAt: string }[]
}

export const categories = {
  BANK: 'Bankalar', DEFENSE: 'Savunma sanayii', TECHNOLOGY: 'Teknoloji',
  TECHNOPARK: 'Teknokentler', PUBLIC: 'Kamu kurumları',
}

export interface Entry {
  code: string
  name: string
  category: keyof typeof categories
  status: Source['status']
  officialUrl: string | null
  researchedAt: string | null
}

export class MissingJob extends Error {}

export async function readCatalog(path: string, signal: AbortSignal): Promise<Detail | Entry[]> {
  const response = await fetch('/api/v1/' + path, { signal, cache: 'no-store' })
  if (response.status === 404 && path.startsWith('jobs/')) throw new MissingJob()
  if (!response.ok) throw new Error('Catalog unavailable')
  const data = await response.json()
  if (path === 'source-directory') {
    if (!Array.isArray(data) || data.some(entry => !Object.hasOwn(categories, entry.category)
      || typeof entry.name !== 'string' || typeof entry.code !== 'string'
      || (entry.officialUrl !== null && typeof entry.officialUrl !== 'string'))) throw new Error('Invalid directory')
  } else if (!validOrigin(data?.job) || typeof data.job.title !== 'string'
    || typeof data.job.company !== 'string' || !Array.isArray(data.job.skills)
    || !data.job.skills.every((skill: unknown) => typeof skill === 'string')
    || !Number.isFinite(Date.parse(data.job.firstPublishedAt)) || !Array.isArray(data.sources)
    || data.sources.some((s: Detail['sources'][number]) => typeof s.name !== 'string' || !Number.isFinite(Date.parse(s.lastSeenAt)))
    || [data.description, data.requirements].some(v => v != null && typeof v !== 'string')) {
    throw new Error('Invalid job')
  }
  return data
}

function fold(value: string) {
  return value.normalize('NFKC').toLocaleLowerCase('tr').replaceAll('ı', 'i').trim()
}

export function filterSources(entries: Entry[], query: string, category: string) {
  const term = fold(query)
  return entries.filter(entry => (!category || entry.category === category) && fold(entry.name).includes(term))
    .sort((a, b) => a.name.localeCompare(b.name, 'tr'))
}

export function returnLink(search: string) {
  if (search === '?from=notifications') return '/notifications'
  const params = new URLSearchParams(search)
  if (params.get('from') === 'saved') {
    params.delete('from')
    return '/saved-jobs' + (params.size ? '?' + params.toString() : '')
  }
  return search === '?from=dashboard' ? '/dashboard#recent' : '/jobs' + search
}
