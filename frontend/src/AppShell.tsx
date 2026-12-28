import { BookmarkIcon } from './Bookmark'
import { useIdentity } from './useIdentity'
import { unreadCount } from './monitoringApi'
import { useEffect, useRef, useState } from 'react'

const paths = {
  target: 'M12 2a10 10 0 1 0 10 10 M12 7a5 5 0 1 0 5 5 M12 12l9-9 M17 3h4v4',
  bell: 'M18 8a6 6 0 1 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9M10 21h4',
  board: 'M3 4h18v16H3z M9 4v16 M15 4v16 M3 10h6 M9 15h6 M15 12h6',
  account: 'M17 7a5 5 0 1 1-10 0 5 5 0 1 1 10 0 M3 22a9 8 0 0 1 18 0',
  external: 'M14 3h7v7 M21 3L10 14 M10 5H4v15h15v-6',
  search: 'M18 10a8 8 0 1 1-16 0 8 8 0 1 1 16 0 M16 16l6 6',
  filters: 'M3 7h4m4 0h10M3 17h10m4 0h4 M7 5h4v4H7z M13 15h4v4h-4z',
  pin: 'M20 10c0 5-8 12-8 12S4 15 4 10a8 8 0 1 1 16 0 M15 10a3 3 0 1 1-6 0 3 3 0 1 1 6 0',
  monitor: 'M2 4h20v13H2z M12 17v4 M7 21h10',
  arrow: 'M14 5l7 7-7 7 M3 12h18',
  overview: 'M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z',
  recent: 'M3 7h18v14H3z M8 7V3h8v4 M3 12q9 4 18 0 M12 13v3',
  sources: 'M2 7l10-5 10 5-10 5z M2 12l10 5 10-5 M2 17l10 5 10-5',
  refresh: 'M20 10a8 8 0 1 0-1 7 M20 4v6h-6',
  menu: 'M3 6h18 M3 12h18 M3 18h18',
  back: 'M10 5l-7 7 7 7 M3 12h18',
}

export function Icon({ name }: { name: keyof typeof paths }) {
  return <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor"
    strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d={paths[name]} /></svg>
}

function IdentityLink({ current }: { current: string }) {
  const { state } = useIdentity(false)
  const signedIn = typeof state === 'object' && state.session.authenticated
  const [unread,count] = useState<number>()
  useEffect(() => {
    count(undefined)
    if (!signedIn) return
    const controller = new AbortController()
    const load = () => {
      if (!document.hidden) unreadCount(controller.signal).then(data => {
        if (!controller.signal.aborted) count(data)
      }).catch(() => { if (!controller.signal.aborted) count(undefined) })
    }
    load()
    const timer = setInterval(load,60000)
    window.addEventListener('inbox-change',load)
    return () => { clearInterval(timer); controller.abort(); window.removeEventListener('inbox-change',load) }
  },[signedIn])
  return <>
    {signedIn && <a href="/matches" aria-current={current==='matches'?'page':undefined}><Icon name="target" />Sana Özel</a>}
    {signedIn && unread !== undefined && <a href="/notifications" aria-current={current === 'notifications' ? 'page' : undefined}>
      <Icon name="bell" />Bildirimler{unread>0 && <span aria-label={unread+' okunmamış'}>({unread})</span>}</a>}
    {signedIn && <a href="/saved-jobs" aria-current={current === 'saved-jobs' ? 'page' : undefined}>
      <BookmarkIcon />Kaydedilen ilanlar</a>}
    {signedIn && <a href="/applications" aria-current={current === 'applications' ? 'page' : undefined}>
      <Icon name="board" />Başvurularım</a>}
    <a aria-current={current === 'account' ? 'page' : undefined} href={signedIn ? '/account' : '/login'}>
    <Icon name="account" />{signedIn ? 'Hesabım' : 'Giriş yap'}</a></>
}

const sections = [
  ['dashboard', 'overview', 'Genel bakış'],
  ['jobs', 'search', 'İlanları keşfet'],
  ['sources', 'sources', 'Kaynak rehberi'],
] as const

export function Navigation({ current }: { current: 'dashboard' | 'jobs' | 'sources' | 'account' | 'saved-jobs' | 'applications' | 'notifications' | 'matches' }) {
  const [open, setOpen] = useState(false)
  const toggle = useRef<HTMLButtonElement>(null)
  return <header className="rail" onKeyDown={event => {
    if (event.key === 'Escape') { setOpen(false); toggle.current?.focus() }
  }}>
    <a className="wordmark" href="/"><span className="brand-symbol" aria-hidden="true"><span /></span>
      CareerRadar<span className="brand-period">.</span></a>
    <button className="menu-toggle" ref={toggle} aria-expanded={open} aria-controls="navigation"
      onClick={() => setOpen(!open)}><Icon name="menu" />Menü</button>
    <nav id="navigation" aria-label="Uygulama" data-open={open}>
      {sections.map(([path, icon, label]) => <a key={path} href={'/' + path}
        aria-current={current === path ? 'page' : undefined}><Icon name={icon} />{label}</a>)}
      <IdentityLink current={current} />
      <a className="return-home" href="/"><Icon name="back" />Ana sayfa</a>
    </nav>
  </header>
}

export const cityNames: Record<string, string> = { '06': 'Ankara', '34': 'İstanbul', '35': 'İzmir' }
export const modes = { HYBRID: 'Hibrit', REMOTE: 'Uzaktan', ONSITE: 'Ofiste' }
export const levels = { INTERN: 'Staj', NEW_GRAD: 'Yeni mezun', JUNIOR: 'Junior' }
export const sourceNames: Record<string, string> = { JOBICY: 'Jobicy', DEMO_JSON: 'Demo JSON', DEMO_FEED: 'Demo Feed' }
const date = new Intl.DateTimeFormat('tr-TR', {
  day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit', timeZone: 'Europe/Istanbul',
})

export function Timestamp({ value }: { value: string }) {
  return <time dateTime={value}>{date.format(new Date(value))}</time>
}
