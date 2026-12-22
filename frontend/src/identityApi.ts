export interface Session {
  authenticated: boolean
  loginAvailable: boolean
  csrfToken: string
  timeoutSeconds: number
}

export interface Account { id: string, createdAt: string }

export class ExpiredSession extends Error {}

const options = { credentials: 'same-origin', cache: 'no-store', redirect: 'error' } as const

export async function readSession(signal: AbortSignal): Promise<Session> {
  const response = await fetch('/api/v1/session', { ...options, signal })
  if (!response.ok) throw new Error('Session unavailable')
  const data = await response.json()
  if (typeof data?.authenticated !== 'boolean' || typeof data.loginAvailable !== 'boolean'
    || !Number.isInteger(data.timeoutSeconds) || data.timeoutSeconds <= 0
    || typeof data.csrfToken !== 'string' || !data.csrfToken) throw new Error('Invalid session')
  return data
}

export async function readAccount(signal: AbortSignal): Promise<Account> {
  const response = await fetch('/api/v1/me', { ...options, signal })
  if (response.status === 401) throw new ExpiredSession()
  if (!response.ok) throw new Error('Account unavailable')
  const data = await response.json()
  if (typeof data?.id !== 'string' || !Number.isFinite(Date.parse(data.createdAt))) throw new Error('Invalid account')
  return data
}

export async function logout(csrf: string) {
  const response = await fetch('/api/v1/auth/logout', {
    ...options, method: 'POST', headers: { 'X-CSRF-TOKEN': csrf }, signal: AbortSignal.timeout(10000),
  })
  if (response.status === 401 || response.status === 403) throw new ExpiredSession()
  if (response.status !== 204) throw new Error('Logout failed')
}
