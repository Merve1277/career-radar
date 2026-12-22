import { Bookmark, Bookmarks } from './Bookmark'
import { useEffect, useId, useRef, useState } from 'react'
import { Icon, Navigation, Timestamp, cityNames, levels, modes, sourceNames } from './AppShell'
import { regions, rank, employment, parseFilters, queryString, searchJobs, sorts, updateFilters,
  type Filters, type Job, type JobPage } from './jobsApi'
import './dashboard.css'
import './discovery.css'

const demoGroups = [
  ['cityCode', 'Şehir', cityNames],
  ['level', 'Deneyim', levels],
  ['employmentType', 'İstihdam türü', employment],
  ['workMode', 'Çalışma biçimi', modes],
] as const
const realGroups = [
  ['eligibility', 'Coğrafi uygunluk', regions],
  ['source', 'Kaynak', { JOBICY: 'Jobicy' }],
  ['level', 'Deneyim', { JUNIOR: 'Junior', INTERN: 'Stajyer' }],
  ['employmentType', 'İstihdam türü', employment],
] as const
const tech: Record<string, string> = { java: 'Java', typescript: 'TypeScript', sql: 'SQL' }

function Choice({ label, value, options, change, all = true }: {
  label: string, value: string, options: Record<string, string>, change: (value: string) => void, all?: boolean,
}) {
  const id = useId()
  return <div className="choice"><label htmlFor={id}>{label}</label>
    <select id={id} value={value} onChange={e => change(e.target.value)}>
      {all && <option value="">Tümü</option>}
      {Object.entries(options).map(([key, text]) => <option key={key} value={key}>{text}</option>)}
    </select>
  </div>
}

export function JobCard({ job, search = '' }: { job: Job, search?: string }) {
  const studio = job.company.match(/^Demo Fictional Studio ([123])$/)?.[1]
  return <article className="listing">
    <div className="listing-top">
      <div className="studio" aria-hidden="true" data-studio={studio}>{studio ? 'S' + studio : job.company[0]}</div>
      <div>
        <h3><a className="job-link" href={'/jobs/' + job.id + search}>
          {job.title.replace(/^Demo — /, '')}<Icon name="arrow" /></a></h3>
        <div className="company">{job.company}</div>
      </div>
      <div className="listing-tools"><span className="demo-label">{job.isDemo ? 'Demo' : 'Jobicy'}</span><Bookmark job={job} /></div>
    </div>
    <div className="facts">
      <span><Icon name="pin" />{job.eligibility ? regions[job.eligibility] : job.cityCode ? cityNames[job.cityCode] ?? job.cityCode : 'Şehir belirtilmemiş'}</span>
      <span><Icon name="monitor" />{job.workMode ? modes[job.workMode] : 'Çalışma biçimi belirtilmemiş'}</span>
      <span><Icon name="recent" />{job.employmentType ? employment[job.employmentType] : 'İstihdam türü belirtilmemiş'}</span>
      {!(job.level === 'INTERN' && job.employmentType === 'INTERNSHIP') &&
        <span className="experience">{job.level ? levels[job.level] : rank(job)}</span>}
    </div>
    <footer>
      {!job.isDemo && <div>Yayın <Timestamp value={job.firstPublishedAt} /></div>}
      {!!job.skills.length && <div className="technologies">{job.skills.map(skill => <span key={skill}>{tech[skill] ?? skill}</span>)}</div>}
      <div>{job.isDemo ? (sourceNames[job.sourceCode] ?? job.sourceCode) + ' · Son görülme' : 'Durum kontrolü'} <Timestamp value={job.verifiedAt ?? job.lastSeenAt} /></div>
    </footer>
  </article>
}

export function Pagination({ data, change }: { data: JobPage, change: (page: number) => void }) {
  if (data.totalPages < 2) return null
  return <nav className="pages" aria-label="İlan sayfaları">
    <button disabled={!data.page} onClick={() => change(data.page - 1)} aria-label="Önceki sayfa"><Icon name="back" /></button>
    <span>Sayfa {data.page + 1} / {data.totalPages}</span>
    <button disabled={!data.hasNext} onClick={() => change(data.page + 1)} aria-label="Sonraki sayfa"><Icon name="arrow" /></button>
  </nav>
}

type Result = JobPage | 'loading' | 'error' | 'invalid'

export default function Discovery() {
  const [filters, setFilters] = useState(() => parseFilters(location.search))
  const [draft, setDraft] = useState(filters.q)
  const [expanded, setExpanded] = useState(false)
  const [result, setResult] = useState<Result>('loading')
  const [revision, setRevision] = useState(0)
  const results = useRef<HTMLElement>(null)
  const [enabled, setEnabled] = useState(false)
  const real = enabled && filters.view !== 'DEMO'
  const groups = real ? realGroups : enabled ? [...demoGroups,
    ['source', 'Kaynak', { DEMO_JSON: 'Demo JSON', DEMO_FEED: 'Demo Feed' }] as const] : demoGroups
  const active = groups.filter(([field]) => filters[field])
  const count = active.length + filters.skill.length
  const filtered = count > 0 || !!filters.q

  useEffect(() => {
    document.title = 'İlanları keşfet · CareerRadar'
    function restore() {
      const next = parseFilters(location.search)
      setDraft(next.q)
      setResult('loading')
      setFilters(next)
    }
    window.addEventListener('popstate', restore)
    return () => window.removeEventListener('popstate', restore)
  }, [])

  useEffect(() => {
    const controller = new AbortController()
    searchJobs(filters, AbortSignal.any([controller.signal, AbortSignal.timeout(10000)]))
      .then(data => { if (!controller.signal.aborted) { setEnabled(!!data.liveEnabled); setResult(data) } })
      .catch(error => {
        if (!controller.signal.aborted) setResult(error instanceof RangeError ? 'invalid' : 'error')
      })
    return () => controller.abort()
  }, [filters, revision])

  function apply(change: Partial<Filters>) {
    const next = updateFilters(filters, change)
    const params = queryString(next)
    const url = '/jobs' + (params ? '?' + params : '')
    if (location.pathname + location.search !== url) history.pushState(null, '', url)
    setFilters(next)
    setResult('loading')
    if (change.q !== undefined) setDraft(next.q)
  }

  function clear() { apply({ ...parseFilters(''), view: filters.view }) }
  function go(page: number) {
    apply({ page })
    results.current?.focus({ preventScroll: true })
    results.current?.scrollIntoView()
  }

  return <div className="dashboard discovery">
    <a className="skip-link" href="#jobs">İçeriğe geç</a>
    <Navigation current="jobs" />
    <main id="jobs" tabIndex={-1}>
      <h1>İlanları keşfet</h1>
      {enabled && <div className="catalog-switch" role="group" aria-label="İlan türü">
        {['REAL','DEMO'].map(view => <button key={view} aria-pressed={real === (view === 'REAL')}
          onClick={() => apply({ ...parseFilters(''), view })}>{view === 'REAL' ? 'Gerçek ilanlar' : 'Demo ilanları'}</button>)}
      </div>}
      {real ? <p className="catalog-note">Jobicy’den alınan uzaktan çalışma ilanları. Türkiye uygunluğunu başvurmadan önce kaynaktan kontrol et.</p>
        : result !== 'loading' && <p className="demo-note"><strong>Demo verileri</strong> İlanlar kurgusaldır. Başvuru yapılamaz.</p>}
      <div className="search-panel">
        <label className="query-label" htmlFor="catalog-query">İlan ara</label>
        <form role="search" onSubmit={event => { event.preventDefault(); apply({ q: draft.trim() }) }}>
          <Icon name="search" />
          <input id="catalog-query" type="search" name="q" maxLength={100}
            placeholder={real ? 'Pozisyon veya şirket' : 'İş, şirket, teknoloji'} value={draft} onChange={e => setDraft(e.target.value)} />
          <button type="submit">Ara</button>
        </form>
        <button className="filter-toggle" aria-expanded={expanded} aria-controls="filters"
          onClick={() => setExpanded(!expanded)}><Icon name="filters" />Filtreler{count ? ' (' + count + ')' : ''}</button>
        <div id="filters" data-expanded={expanded}>
          {groups.map(([field, label, options]) => <Choice key={field} label={label} value={filters[field]}
            options={options} change={value => apply({ [field]: value })} />)}
        </div>
      </div>
      {filtered && <div className="applied">
        {filters.q && <button onClick={() => apply({ q: '' })}>{filters.q}<span aria-hidden="true"> ×</span><span className="sr-only"> aramasını kaldır</span></button>}
        {active.map(([field, label, options]) => <button key={field}
          onClick={() => apply({ [field]: '' })}>{label} · {(options as Record<string, string>)[filters[field]] ?? filters[field]}
          <span aria-hidden="true"> ×</span><span className="sr-only"> filtresini kaldır</span></button>)}
        {filters.skill.map((skill, i) => <button key={i} onClick={() => apply({ skill: filters.skill.filter((_, j) => i !== j) })}>
          {skill}<span aria-hidden="true"> ×</span><span className="sr-only"> filtresini kaldır</span></button>)}
        <button className="clear" onClick={clear}>Tümünü temizle</button>
      </div>}
      <section className="results" ref={results} tabIndex={-1} aria-label="Arama sonuçları">
        <div className="results-head">
          <h2 aria-live="polite">{typeof result === 'object' ? result.totalItems + (real ? ' gerçek ilan' : ' demo ilanı') : 'Arama sonuçları'}</h2>
          <Choice label="Sıralama" all={false} value={filters.sort} options={sorts} change={sort => apply({ sort })} />
        </div>
        {result === 'loading' ? <p className="feedback" role="status">İlanlar yükleniyor…</p>
          : result === 'invalid' ? <div className="feedback" role="alert">Arama parametreleri geçersiz.
            <button onClick={clear}>Aramayı sıfırla</button></div>
          : result === 'error' ? <div className="feedback" role="alert">İlanlar yüklenemedi. Bağlantınızı kontrol edin.
            <button onClick={() => { setResult('loading'); setRevision(v => v + 1) }}>Tekrar dene</button></div>
          : !result.items.length ? <div className="feedback" role="status">
            {result.totalItems ? <>Bu sayfada ilan yok.<button onClick={() => go(0)}>İlk sayfaya dön</button></>
              : filtered ? <>Bu aramayla eşleşen ilan yok.<button onClick={clear}>Tüm ilanları göster</button></>
                : <>{real ? 'Henüz açık gerçek ilan yok.' : 'Henüz açık demo ilanı yok.'}<button onClick={() => apply({})}>Yenile</button></>}
          </div> : <>
            <Bookmarks jobs={result.items}>{result.items.map(job => <JobCard key={job.id} job={job} search={location.search} />)}</Bookmarks>
            <Pagination data={result} change={go} />
          </>}
      </section>
    </main>
  </div>
}
