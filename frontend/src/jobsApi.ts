import { validOrigin, type RecentJob } from './dashboardApi'

export const employment = { FULL_TIME: 'Tam zamanlı', PART_TIME: 'Yarı zamanlı', INTERNSHIP: 'Staj' }
export const sorts = { NEWEST: 'En yeni', OLDEST: 'En eski', TITLE: 'İlan başlığı (A–Z)' }

export interface Job extends RecentJob {
  eligibility?: keyof typeof regions
  region?: string
  sourceLevels?: string
  sourceTypes?: string
  applyUrl?: string
  verifiedAt?: string
  employmentType: keyof typeof employment | null
  skills: string[]
}

export interface JobPage {
  liveEnabled?: boolean
  items: Job[]
  page: number
  size: number
  totalItems: number
  totalPages: number
  hasNext: boolean
}

export interface Filters {
  view: string
  source: string
  eligibility: string
  q: string
  cityCode: string
  level: string
  employmentType: string
  workMode: string
  sort: string
  page: number
  size: number
  skill: string[]
}

export function parseFilters(search: string): Filters {
  const params = new URLSearchParams(search)
  const get = (key: string) => params.get(key) ?? ''
  const number = (key: string, fallback: number) => {
    if (!params.has(key)) return fallback
    const raw = get(key)
    return params.getAll(key).length === 1 && /^[0-9]{1,10}$/.test(raw) ? Number(raw) : NaN
  }
  return {
    view: get('view'), source: get('source'), eligibility: get('eligibility'), q: get('q'), cityCode: get('cityCode'), level: get('level'), employmentType: get('employmentType'),
    workMode: get('workMode'), sort: get('sort') || 'NEWEST', page: number('page', 0),
    size: number('size', 6), skill: params.getAll('skill'),
  }
}

export function queryString(filters: Filters) {
  const params = new URLSearchParams()
  for (const key of ['q', 'cityCode', 'level', 'employmentType', 'workMode', 'view', 'source', 'eligibility'] as const) {
    if (filters[key]) params.set(key, filters[key])
  }
  for (const skill of filters.skill) params.append('skill', skill)
  if (filters.sort !== 'NEWEST') params.set('sort', filters.sort)
  if (filters.page !== 0) params.set('page', String(filters.page))
  if (filters.size !== 6) params.set('size', String(filters.size))
  return params.toString()
}

export function updateFilters(current: Filters, change: Partial<Filters>): Filters {
  return { ...current, page: 0, ...change }
}

export async function searchJobs(filters: Filters, signal: AbortSignal): Promise<JobPage> {
  if (!Number.isInteger(filters.page) || !Number.isInteger(filters.size)
    || filters.page < 0 || filters.page > 2147483647 || filters.size < 1 || filters.size > 50) {
    throw new RangeError('Invalid filters')
  }
  const params = new URLSearchParams(queryString(filters))
  params.set('size', String(filters.size))
  const response = await fetch('/api/v1/jobs?' + params, { signal, cache: 'no-store' })
  if (response.status === 400) throw new RangeError('Invalid filters')
  if (!response.ok) throw new Error('Search unavailable')
  const data: JobPage = await response.json()
  if (!Array.isArray(data.items) || data.page !== filters.page || data.size !== filters.size
    || !Number.isSafeInteger(data.totalItems) || data.totalItems < 0
    || data.totalPages !== Math.ceil(data.totalItems / data.size)
    || data.hasNext !== (data.page + 1 < data.totalPages)
    || data.items.some(job => !validOrigin(job) || typeof job.title !== 'string'
      || typeof job.company !== 'string' || !Array.isArray(job.skills)
      || !job.skills.every(skill => typeof skill === 'string') || !Number.isFinite(Date.parse(job.lastSeenAt)))) {
    throw new Error('Invalid search response')
  }
  return data
}

export const regions = { TURKIYE: 'Türkiye', WORLDWIDE: 'Dünya geneli', UNCONFIRMED: 'Türkiye teyitsiz' }
const ranks: Record<string,string> = { senior:'Kıdemli', director:'Yönetici', midweight:'Orta seviye', 'entry-level':'Giriş seviyesi', junior:'Junior' }
export function rank(job: Job) {
  return job.sourceLevels?.split(',').map(value => ranks[value] ?? value).join(' · ') || 'Seviye belirtilmemiş'
}
