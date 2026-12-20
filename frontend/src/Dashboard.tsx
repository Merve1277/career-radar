import { useEffect, useRef, useState } from 'react'
import { fetchOverview, type Overview, type RecentJob, type Source } from './dashboardApi'
import './dashboard.css'

const paths = {
  overview: 'M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z',
  recent: 'M3 7h18v14H3z M8 7V3h8v4 M3 12q9 4 18 0 M12 13v3',
  sources: 'M2 7l10-5 10 5-10 5z M2 12l10 5 10-5 M2 17l10 5 10-5',
  refresh: 'M20 10a8 8 0 1 0-1 7 M20 4v6h-6',
  menu: 'M3 6h18 M3 12h18 M3 18h18',
  back: 'M10 5l-7 7 7 7 M3 12h18',
}

function Icon({ name }: { name: keyof typeof paths }) {
  return <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor"
    strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><path d={paths[name]} /></svg>
}

const sections = { overview: 'Genel bakış', recent: 'Son ilanlar', sources: 'Kaynaklar' } as const

function Navigation({ ready }: { ready: boolean }) {
  const [open, setOpen] = useState(false)
  const toggle = useRef<HTMLButtonElement>(null)
  const [hash, setHash] = useState(location.hash)
  useEffect(() => {
    const update = () => setHash(location.hash)
    window.addEventListener('hashchange', update)
    return () => window.removeEventListener('hashchange', update)
  }, [])
  return <header className="rail" onKeyDown={event => {
    if (event.key === 'Escape') { setOpen(false); toggle.current?.focus() }
  }}>
    <a className="wordmark" href="/"><span className="brand-symbol" aria-hidden="true"><span /></span>
      CareerRadar<span className="brand-period">.</span></a>
    <button className="menu-toggle" ref={toggle} aria-expanded={open} aria-controls="navigation"
      onClick={() => setOpen(!open)}><Icon name="menu" />Menü</button>
    <nav id="navigation" aria-label="Pano" data-open={open}>
      {(Object.keys(sections) as Array<keyof typeof sections>).map(id =>
        (ready || id === 'overview') && <a key={id} href={'#' + id} onClick={() => setOpen(false)}
          aria-current={(hash || '#overview') === '#' + id ? 'location' : undefined}>
          <Icon name={id} />{sections[id]}</a>)}
      <a className="return-home" href="/"><Icon name="back" />Ana sayfa</a>
    </nav>
  </header>
}

const cityNames: Record<string, string> = { '06': 'Ankara', '34': 'İstanbul', '35': 'İzmir' }
const modes = { HYBRID: 'Hibrit', REMOTE: 'Uzaktan', ONSITE: 'Ofiste' }
const levels = { INTERN: 'Staj', NEW_GRAD: 'Yeni mezun', JUNIOR: 'Junior' }
const sourceNames: Record<string, string> = { DEMO_JSON: 'Demo JSON', DEMO_FEED: 'Demo Feed' }
const date = new Intl.DateTimeFormat('tr-TR', {
  day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit', timeZone: 'Europe/Istanbul',
})

function Timestamp({ value }: { value: string }) {
  return <time dateTime={value}>{date.format(new Date(value))}</time>
}

function JobRow({ job }: { job: RecentJob }) {
  return <li className="job-row">
    <div>
      <h3>{job.title.replace(/^Demo — /, '')}</h3>
      <p>{job.company} · {job.cityCode ? cityNames[job.cityCode] ?? job.cityCode : 'Şehir belirtilmemiş'}</p>
      <p>{job.workMode ? modes[job.workMode] : 'Çalışma biçimi belirtilmemiş'} · {job.level ? levels[job.level] : 'Seviye belirtilmemiş'}</p>
    </div>
    <div className="attribution">
      <strong>{sourceNames[job.sourceCode] ?? job.sourceCode}</strong>
      <p>Son görülme <Timestamp value={job.lastSeenAt} /></p>
    </div>
  </li>
}

function SourceRow({ source }: { source: Source }) {
  return <li className="source-row">
    <h3>{sourceNames[source.code] ?? source.name}</h3>
    <span data-available={source.available}>{source.available ? 'İzinli' : 'Kapalı'}</span>
    <p>{!source.isDemo ? (source.status === 'PERMISSION_REQUIRED' ? 'Canlı erişim için izin gerekiyor.' : 'Canlı erişim kapalı.')
      : !source.available ? 'Katalog erişimi kapalı.' : source.lastSuccessAt ?
        <>Son aktarım <Timestamp value={source.lastSuccessAt} /></> : 'Henüz veri aktarılmadı.'}</p>
  </li>
}

export function DashboardContent({ data }: { data: Overview }) {
  return <>
    <div className="metrics"><dl>
      <div><dt>Açık ilan</dt><dd>{data.openJobs}</dd></div>
      <div><dt>Staj ilanı</dt><dd>{data.internships}</dd></div>
      <div><dt>Şehir</dt><dd>{data.cities}</dd></div>
      </dl><div className="scope-art" aria-hidden="true"><i /><i /></div>
    </div>
    <div className="dashboard-columns">
      <section id="recent" tabIndex={-1}>
        <h2>Son ilanlar</h2>
        {data.recentJobs.length ? <ul>{data.recentJobs.map(job => <JobRow job={job} key={job.id} />)}</ul>
          : <p className="notice">Henüz açık demo ilanı yok. Veri aktarıldıktan sonra panoyu yenileyin.</p>}
      </section>
      <section id="sources" tabIndex={-1}>
        <h2>Kaynaklar</h2>
        {data.sources.length ? <ul>{data.sources.map(source => <SourceRow source={source} key={source.code} />)}</ul>
          : <p className="notice">Kayıtlı kaynak yok.</p>}
      </section>
    </div>
  </>
}

export default function Dashboard() {
  const [state, setState] = useState<Overview | 'loading' | 'error'>('loading')
  const [revision, setRevision] = useState(0)
  useEffect(() => {
    document.title = 'Genel bakış · CareerRadar'
    const controller = new AbortController()
    const signal = AbortSignal.any([controller.signal, AbortSignal.timeout(10000)])
    fetchOverview(signal).then(data => {
      if (!controller.signal.aborted) setState(data)
    }).catch(() => { if (!controller.signal.aborted) setState('error') })
    return () => controller.abort()
  }, [revision])
  const ready = typeof state === 'object'
  useEffect(() => {
    if (ready && ['#recent', '#sources'].includes(location.hash)) {
      document.getElementById(location.hash.slice(1))?.scrollIntoView()
    }
  }, [ready])
  return <div className="dashboard">
    <a className="skip-link" href="#overview">İçeriğe geç</a>
    <Navigation ready={ready} />
    <main id="overview" tabIndex={-1}>
      <div className="dashboard-heading">
        <h1>Genel bakış</h1>
        <button disabled={state === 'loading'} onClick={() => { setState('loading'); setRevision(v => v + 1) }}>
          <Icon name="refresh" />{state === 'error' ? 'Tekrar dene' : 'Yenile'}
        </button>
      </div>
      <p className="demo-note"><strong>Demo verileri</strong> İlanlar kurgusaldır. Başvuru yapılamaz.</p>
      <div role="status" className={ready ? 'sr-only' : 'notice'}>
        {ready ? 'Pano güncellendi.' : state === 'loading' ? 'Pano yükleniyor…' : 'Pano yüklenemedi. Bağlantınızı kontrol edip tekrar deneyin.'}
      </div>
      {ready && <DashboardContent data={state} />}
    </main>
  </div>
}
