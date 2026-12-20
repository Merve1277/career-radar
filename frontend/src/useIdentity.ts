import { useEffect, useState } from 'react'
import { ExpiredSession, readAccount, readSession, type Account, type Session } from './identityApi'

export type State = 'loading' | 'error' | 'expired' | { session: Session, account?: Account }

export function useIdentity(accountPage: boolean) {
  const [state, setState] = useState<State>('loading')
  const [revision, setRevision] = useState(0)
  function reload() {
    setState('loading')
    setRevision(n => n + 1)
  }
  useEffect(() => {
    const controller = new AbortController()
    let expiry: number | undefined
    const signal = AbortSignal.any([controller.signal, AbortSignal.timeout(10000)])
    async function load() {
      try {
        const session = await readSession(signal)
        if (controller.signal.aborted) return
        if (session.authenticated) {
          expiry = window.setTimeout(() => {
            controller.abort()
            setState('expired')
          }, session.timeoutSeconds * 1000)
        }
        if (accountPage && !session.authenticated) { setState('expired'); return }
        const account = accountPage ? await readAccount(signal) : undefined
        if (!controller.signal.aborted) setState({ session, account })
      } catch (error) {
        if (!controller.signal.aborted) setState(error instanceof ExpiredSession ? 'expired' : 'error')
      }
    }
    void load()
    function restore(event: PageTransitionEvent) { if (event.persisted) reload() }
    function visible() { if (document.visibilityState === 'visible') reload() }
    window.addEventListener('pageshow', restore)
    document.addEventListener('visibilitychange', visible)
    return () => {
      window.clearTimeout(expiry)
      controller.abort()
      window.removeEventListener('pageshow', restore)
      document.removeEventListener('visibilitychange', visible)
    }
  }, [accountPage, revision])
  return { state, reload }
}
