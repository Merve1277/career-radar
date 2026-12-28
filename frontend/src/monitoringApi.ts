export interface Sync {
  enabled: boolean
  lastSuccess: string | null
  nextRun: string | null
  freshness: 'EMPTY' | 'STALE' | 'RECENT'
  lastStatus: 'RUNNING' | 'SUCCESS' | 'FAILED' | 'PARTIAL' | null
  discovered: number
  updated: number
  active: number
  closed: number
  unknown: number
}

export interface Notice {
  id: string
  jobId: string | null
  applicationId?: string
  eventDate?: string
  deadlineTime?: string
  leadDays?: number
  demo?: boolean
  title: string
  company: string
  availability: 'DEADLINE' | 'EXAM' | 'INTERVIEW' | 'ACTIVE' | 'CLOSED' | 'UNKNOWN' | 'EXPIRED'
  createdAt: string
  read: boolean
}

export interface Inbox {
  catalogEnabled: boolean
  relevantOnly: boolean
  enabled: boolean
  baseline: string | null
  unread: number
  items: Notice[]
  hasMore: boolean
}

async function call(path: string, signal?: AbortSignal, csrf?: string, body?: object) {
  const response = await fetch('/api/v1/' + path, {
    credentials: 'same-origin', cache: 'no-store', redirect: 'error',
    signal: signal ? AbortSignal.any([signal, AbortSignal.timeout(10000)]) : AbortSignal.timeout(10000),
    ...(csrf !== undefined && { method:'PUT', headers:{ 'X-CSRF-TOKEN': csrf, 'Content-Type':'application/json' },
      body: JSON.stringify(body) }),
  })
  if (!response.ok) throw new Error(String(response.status))
  return response.status === 204 ? undefined : response.json()
}

export const monitoring = (signal: AbortSignal): Promise<Sync> => call('monitoring', signal)
export const inbox = (page: number, signal: AbortSignal): Promise<Inbox> =>
  call('me/notifications?page=' + page, signal)
export const setPreference = (enabled: boolean, csrf: string, relevantOnly?: boolean) =>
  call('me/notifications/preferences', undefined, csrf, { enabled, relevantOnly })
export const markRead = (id: string, csrf: string) =>
  call('me/notifications/' + encodeURIComponent(id) + '/read', undefined, csrf)
export const unreadCount = (signal: AbortSignal): Promise<number> => call('me/notifications/unread', signal)
