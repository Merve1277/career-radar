import { Bookmark, Bookmarks } from './Bookmark'
import { useEffect, useState } from 'react'
import { Icon, Navigation, Timestamp, cityNames, levels, modes, sourceNames } from './AppShell'
import { employment, regions, rank } from './jobsApi'
import { categories, filterSources, MissingJob, readCatalog, returnLink, type Detail, type Entry } from './catalogApi'
import './dashboard.css'
import './discovery.css'
import './catalog.css'

function useCatalog(path: string, title: string) {
  const [state, setState] = useState<Detail | Entry[] | 'loading' | 'missing' | 'error'>('loading')
  const [revision, setRevision] = useState(0)
  useEffect(() => {
    document.title = title + ' · CareerRadar'
    const controller = new AbortController()
    readCatalog(path, AbortSignal.any([controller.signal, AbortSignal.timeout(10000)]))
      .then(data => { if (!controller.signal.aborted) setState(data) })
      .catch(error => {
        if (!controller.signal.aborted) setState(error instanceof MissingJob ? 'missing' : 'error')
      })
    return () => controller.abort()
  }, [path, title, revision])
  const feedback = state === 'loading' ? <p role="status" className="notice">{title} yükleniyor…</p>
    : state === 'missing' ? <p className="notice" role="status">İlan bulunamadı veya artık yayında değil.</p>
    : state === 'error' ? <div className="feedback" role="alert">{title} yüklenemedi.
      <button onClick={() => { setState('loading'); setRevision(v => v + 1) }}>Tekrar dene</button></div> : null
  return { state, feedback }
}

const technologies: Record<string, string> = { typescript: 'TypeScript', java: 'Java', sql: 'SQL' }

export function DetailContent({ detail }: { detail: Detail }) {
  const { job, sources } = detail
  const facts = [
    job.eligibility ? ['Coğrafi uygunluk', regions[job.eligibility]] : ['Şehir', job.cityCode && (cityNames[job.cityCode] ?? job.cityCode)],
    ['Çalışma biçimi', job.workMode && modes[job.workMode]],
    ['İstihdam türü', job.employmentType && employment[job.employmentType]],
    ['Deneyim', job.level ? levels[job.level] : job.isDemo ? null : rank(job)],
  ]
  return <article>
    <header className="detail-header">
      <div className="listing-tools"><span className="demo-label">{job.isDemo ? 'Demo ilanı' : 'Jobicy'}</span><Bookmark job={job} detail /></div>
      <h1>{job.title.replace(/^Demo — /, '')}</h1>
      <p>{job.company}</p>
      <dl>{facts.map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value || 'Belirtilmemiş'}</dd></div>)}</dl>
    </header>
    <div className="detail-body">
      <div>
        {(job.isDemo || job.skills.length > 0) && <section><h2>Teknolojiler</h2>
          {job.skills.length ? <div className="technologies">{job.skills.map(skill =>
            <span key={skill}>{technologies[skill] ?? skill}</span>)}</div> : <p>Belirtilmemiş</p>}
        </section>}
        {detail.description?.trim() && <section><h2>İlan açıklaması</h2><p>{detail.description}</p></section>}
        {detail.requirements?.trim() && <section><h2>Gereksinimler</h2><p>{detail.requirements}</p></section>}
        {!detail.description?.trim() && !detail.requirements?.trim() &&
          <p className="notice">Bu ilan için açıklama ve gereksinimler paylaşılmamış.</p>}
        {job.isDemo && <p className="demo-warning">Bu ilan kurgusaldır. Başvuru yapılamaz.</p>}
      </div>
      <section className="provenance">
        <h2>İlan kaynakları</h2>
        {!job.isDemo && job.applyUrl && /^https:\/\/jobicy[.]com\/jobs\/[0-9]+-[a-zA-Z0-9_-]+$/.test(job.applyUrl) &&
          <a className="source-visit" target="_blank" rel="noopener noreferrer" href={job.applyUrl}>Jobicy’de görüntüle ↗</a>}
        {job.region && <p>Kaynak bölgesi · {job.region}</p>}
        {sources.map(source => <div key={source.code}>
          <strong>{sourceNames[source.code] ?? source.name}</strong>
          <p>{job.isDemo ? 'Son görülme' : 'Durum kontrolü'} <Timestamp value={job.verifiedAt ?? source.lastSeenAt} /></p>
        </div>)}
        <p>{job.isDemo ? 'Kataloğa eklenme' : 'Yayın tarihi'} <Timestamp value={job.firstPublishedAt} /></p>
      </section>
    </div>
  </article>
}

export function Details({ id }: { id: string }) {
  const { state, feedback } = useCatalog('jobs/' + encodeURIComponent(id), 'İlan detayı')
  const back = returnLink(location.search)
  return <div className="dashboard catalog detail">
    <a className="skip-link" href="#detail">İçeriğe geç</a>
    <Navigation current="jobs" />
    <main id="detail" tabIndex={-1}>
      <a className="back-link" href={back}><Icon name="back" />{back === '/dashboard#recent' ? 'Panoya dön' : back === '/notifications' ? 'Bildirimlere dön' : back.startsWith('/saved-jobs') ? 'Kaydedilen ilanlara dön' : 'İlanlara dön'}</a>
      {typeof state === 'object' && !Array.isArray(state) ? <Bookmarks jobs={[state.job]}><DetailContent detail={state} /></Bookmarks> :
        <><h1>İlan detayı</h1>{feedback}</>}
    </main>
  </div>
}

const statuses = {
  MANUAL_ONLY: 'Yalnızca manuel erişim',
  PERMISSION_REQUIRED: 'Entegrasyon izni gerekiyor',
  UNVERIFIED: 'Kariyer kanalı doğrulanmadı',
  VERIFIED: 'İzin doğrulandı',
}

export function SourceEntry({ entry }: { entry: Entry }) {
  const linked = entry.status !== 'UNVERIFIED' && entry.officialUrl?.startsWith('https://')
  return <li>
    <div><h3>{entry.name}</h3><p>{statuses[entry.status]}</p></div>
    {linked && entry.officialUrl ? <a href={entry.officialUrl} target="_blank" rel="noopener noreferrer"
      aria-label={'Kariyer sayfası · ' + entry.name + ' (yeni sekmede açılır)'}>Kariyer sayfası <Icon name="external" /></a>
      : <span>Bağlantı yok</span>}
  </li>
}

export function Directory() {
  const { state, feedback } = useCatalog('source-directory', 'Kaynak rehberi')
  const [query, setQuery] = useState('')
  const [category, setCategory] = useState('')
  const matches = Array.isArray(state) ? filterSources(state, query, category) : []
  return <div className="dashboard catalog directory">
    <a className="skip-link" href="#directory">İçeriğe geç</a>
    <Navigation current="sources" />
    <main id="directory" tabIndex={-1}>
      <h1>Kaynak rehberi</h1>
      <p className="directory-intro">Kariyer bağlantılarını yeni sekmede açabilirsiniz. CareerRadar bu sayfaları otomatik takip etmiyor.</p>
      {feedback}
      {Array.isArray(state) && <>
        <div className="directory-tools">
          <label><span className="sr-only">Kurum adı</span><Icon name="search" />
            <input type="search" name="institution" placeholder="Kurum adı ara" value={query} onChange={e => setQuery(e.target.value)} /></label>
          <select aria-label="Kategori" value={category} onChange={e => setCategory(e.target.value)}>
            <option value="">Tüm kategoriler</option>
            {Object.entries(categories).map(([key, name]) => <option key={key} value={key}>{name}</option>)}
          </select>
        </div>
        <p className="directory-count" role="status">{matches.length} kurum</p>
        {!matches.length && <div className="feedback">{state.length ? <>Eşleşen kurum bulunamadı.
          <button onClick={() => { setQuery(''); setCategory('') }}>Filtreleri temizle</button></> : 'Rehberde henüz kurum yok.'}</div>}
        {Object.entries(categories).map(([key, name]) => {
          const entries = matches.filter(entry => entry.category === key)
          return entries.length > 0 && <section key={key}>
            <h2>{name}</h2>
            <ul>{entries.map(entry => <SourceEntry key={entry.code} entry={entry} />)}</ul>
          </section>
        })}
      </>}
    </main>
  </div>
}
