import { createContext, useContext, useEffect, useState, type ReactNode } from 'react'
import type { RecentJob } from './dashboardApi'
import { ExpiredSession } from './identityApi'
import { useIdentity } from './useIdentity'
import { savedIds, UnavailableJob, updateSaved } from './savedApi'
import './saved.css'

type State = 'busy' | 'anonymous' | 'error' | { ids: string[], csrf: string }
const Context = createContext<{ state: State, retry: () => void, change: (id: string, saved: boolean) => void } | null>(null)

export function Bookmarks({ jobs, children }: { jobs: RecentJob[], children: ReactNode }) {
  const { state: identity, reload } = useIdentity(false)
  const [state, setState] = useState<State>('busy')
  const ids = jobs.map(job => job.id).join(',')
  useEffect(() => {
    if (identity === 'loading' || identity === 'error') {
      setState(identity === 'loading' ? 'busy' : 'error')
      return
    }
    if (identity === 'expired' || !identity.session.authenticated) { setState('anonymous'); return }
    const controller = new AbortController()
    setState('busy')
    savedIds(ids, AbortSignal.any([controller.signal, AbortSignal.timeout(10000)]))
      .then(list => { if (!controller.signal.aborted) setState({ ids: list, csrf: identity.session.csrfToken }) })
      .catch(error => { if (!controller.signal.aborted) setState(error instanceof ExpiredSession ? 'anonymous' : 'error') })
    return () => controller.abort()
  }, [ids, identity])
  function change(id: string, saved: boolean) {
    setState(old => typeof old === 'string' ? old : { ...old,
      ids: saved ? [...old.ids, id] : old.ids.filter(item => item !== id) })
  }
  return <Context.Provider value={{ state, retry: reload, change }}>{children}</Context.Provider>
}

export function BookmarkIcon({ filled = false }: { filled?: boolean }) {
  return <svg width="21" height="21" viewBox="0 0 24 24" fill={filled ? 'currentColor' : 'none'}
    stroke="currentColor" strokeWidth="1.8" strokeLinejoin="round" aria-hidden="true">
    <path d="M5.5 5a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v16L12 16.6 5.5 21Z" /></svg>
}

export function Bookmark({ job, detail = false, remove }: {
  job: RecentJob, detail?: boolean, remove?: () => Promise<void>
}) {
  const context = useContext(Context)
  const state = context?.state ?? 'busy'
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const title = job.title.replace(/^Demo — /, '')
  const saved = !!remove || (typeof state === 'object' && state.ids.includes(job.id))
  const label = saved ? (detail ? 'Kaydedildi · Kaydedilenlerden kaldır' : 'Kaydedilenlerden kaldır') : 'İlanı kaydet'
  if (!remove && state === 'anonymous') return <a className="bookmark" href="/login"
    aria-label={'Kaydetmek için giriş yap · ' + title} title="Kaydetmek için giriş yap">
    <BookmarkIcon />{detail && 'Kaydetmek için giriş yap'}</a>
  async function toggle() {
    if (busy) return
    if (!remove && state === 'error') { context?.retry(); return }
    setBusy(true)
    setError('')
    try {
      if (remove) await remove()
      else if (typeof state === 'object') {
        await updateSaved(job.id, !saved, state.csrf)
        context?.change(job.id, !saved)
      }
    } catch (cause) {
      if (cause instanceof ExpiredSession) context?.retry()
      else setError(cause instanceof UnavailableJob ? 'İlan artık açık değil.' : 'İşlem tamamlanamadı. Tekrar dene.')
    } finally { setBusy(false) }
  }
  const pending = busy || (!remove && state === 'busy')
  const action = pending ? 'Bekleniyor' : state === 'error' && !remove ? 'Kaydı kontrol et' : label
  return <div className="bookmark-wrap">
    <button type="button" className="bookmark" disabled={pending} aria-label={action + ' · ' + title}
      title={action} aria-pressed={saved} data-saved={saved} onClick={() => void toggle()}>
      {pending ? '…' : state === 'error' ? '↻' : <BookmarkIcon filled={saved} />}
      {detail && (saved && !pending ? 'Kaydedildi' : action)}
    </button>
    {error && <span role="alert">{error}</span>}
  </div>
}
