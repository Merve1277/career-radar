export interface RecentJob {
  id: string
  title: string
  company: string
  cityCode: string | null
  level: 'INTERN' | 'NEW_GRAD' | 'JUNIOR' | null
  workMode: 'REMOTE' | 'HYBRID' | 'ONSITE' | null
  firstPublishedAt: string
  lastSeenAt: string
  sourceCode: string
  isDemo: boolean
}

export interface Source {
  code: string
  name: string
  isDemo: boolean
  available: boolean
  status: 'VERIFIED' | 'MANUAL_ONLY' | 'PERMISSION_REQUIRED' | 'UNVERIFIED'
  lastSuccessAt: string | null
}

export interface Overview {
  liveEnabled?: boolean
  demoJobs?: number
  realJobs?: number
  openJobs: number
  internships: number
  cities: number
  recentJobs: RecentJob[]
  sources: Source[]
}

export async function fetchOverview(signal: AbortSignal): Promise<Overview> {
  const response = await fetch('/api/v1/dashboard', { signal, cache: 'no-store' })
  if (!response.ok) throw new Error('Dashboard unavailable')
  const data: Overview = await response.json()
  if (![data.openJobs, data.internships, data.cities].every(n => Number.isSafeInteger(n) && n >= 0)
    || !Array.isArray(data.sources) || !Array.isArray(data.recentJobs)
    || data.recentJobs.some(job => !validOrigin(job) || typeof job.title !== 'string'
      || typeof job.company !== 'string' || !Number.isFinite(Date.parse(job.lastSeenAt)))
    || data.sources.some(source => typeof source.name !== 'string' || typeof source.available !== 'boolean'
      || (source.lastSuccessAt !== null && !Number.isFinite(Date.parse(source.lastSuccessAt))))) {
    throw new Error('Invalid dashboard response')
  }
  return data
}

export function validOrigin(job: RecentJob) {
  return job?.isDemo === true ? job.sourceCode !== 'JOBICY' :
    job?.isDemo === false && job.sourceCode === 'JOBICY'
}
