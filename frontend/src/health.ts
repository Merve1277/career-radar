export type ConnectionStatus = 'checking' | 'ready' | 'unavailable'

export async function checkBackend(signal?: AbortSignal): Promise<ConnectionStatus> {
  try {
    const response = await fetch('/actuator/health/readiness', {
      signal,
      cache: 'no-store',
      headers: { Accept: 'application/json' },
    })
    if (!response.ok) return 'unavailable'
    const payload: unknown = await response.json()
    return typeof payload === 'object' && payload !== null &&
      'status' in payload && payload.status === 'UP' ? 'ready' : 'unavailable'
  } catch {
    return 'unavailable'
  }
}
