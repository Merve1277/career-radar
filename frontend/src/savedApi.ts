import { validOrigin } from './dashboardApi'
import { ExpiredSession } from './identityApi'
import type { Job } from './jobsApi'

export interface SavedPage {
  items: { job: Job, savedAt: string }[]
  totalItems: number
  totalPages: number
  page: number
  size: number
}

export class UnavailableJob extends Error {}
const root = '/api/v1/me/saved-jobs'

async function request(path: string, options: RequestInit) {
  const response = await fetch(root + path, { credentials: 'same-origin', redirect: 'error', cache: 'no-store', ...options })
  if (response.status === 401 || response.status === 403) throw new ExpiredSession()
  if (response.status === 404) throw new UnavailableJob()
  if (!response.ok) throw new Error('Saved jobs unavailable')
  return response
}

export async function savedIds(ids: string, signal: AbortSignal): Promise<string[]> {
  const result = await (await request('/status?' + new URLSearchParams({ ids }), { signal })).json()
  if (!Array.isArray(result) || result.some(id => typeof id !== 'string')) throw new Error('Invalid status')
  return result
}

export async function updateSaved(id: string, save: boolean, csrf: string) {
  await request('/' + encodeURIComponent(id), { method: save ? 'PUT' : 'DELETE',
    headers: { 'X-CSRF-TOKEN': csrf }, signal: AbortSignal.timeout(10000) })
}

export async function listSaved(page: number, sort: string, signal: AbortSignal): Promise<SavedPage> {
  const query = new URLSearchParams({ page: String(page), size: '8', sort })
  const data = await (await request('?' + query, { signal })).json()
  if (!Array.isArray(data?.items) || data.items.some((entry: SavedPage['items'][number]) =>
    !entry?.job?.id || !validOrigin(entry.job) || !Number.isFinite(Date.parse(entry.savedAt)))) throw new Error('Invalid page')
  return data
}
