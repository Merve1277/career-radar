import { ExpiredSession } from './identityApi'

export interface CareerProfile {
  displayName: string
  title: string
  summary: string
  education: string
  experience: string
  skills: string[]
  roles: string[]
  cities: string[]
  industries: string[]
  employmentTypes: string[]
  workModes: string[]
  degree: string
  kpssType: string
  kpssYear: string
  kpssScore: string
  languageExams: string[]
  qualificationCodes: string[]
}

export class InvalidProfile extends Error {}

export async function profileRequest(signal: AbortSignal, update?: { profile: CareerProfile, csrf: string }): Promise<CareerProfile> {
  const response = await fetch('/api/v1/me/profile', {
    signal, cache: 'no-store', credentials: 'same-origin', redirect: 'error',
    ...(update && { method: 'PUT', headers: { 'Content-Type': 'application/json', 'X-CSRF-TOKEN': update.csrf },
      body: JSON.stringify(update.profile) }),
  })
  if (response.status === 401 || response.status === 403) throw new ExpiredSession()
  if (response.status === 400) throw new InvalidProfile()
  if (!response.ok) throw new Error('Profile unavailable')
  return response.json()
}

export function addTag(tags: string[], value: string, skill: boolean) {
  const normalize = (s: string) => s.normalize('NFKC').trim().replace(/\s+/gu, ' ').toLocaleLowerCase(skill ? 'en' : 'tr')
  const tag = normalize(value)
  if (!tag || tag.length > 80 || /[<>]/.test(tag)) throw new InvalidProfile()
  if (tags.some(t => normalize(t) === tag)) return tags
  if (tags.length >= (skill ? 30 : 10)) throw new InvalidProfile()
  return [...tags, tag]
}
