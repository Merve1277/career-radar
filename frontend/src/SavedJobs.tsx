import { useEffect, useState } from 'react'
import { Navigation, Timestamp, cityNames, modes, Icon } from './AppShell'
import { Bookmark, BookmarkIcon } from './Bookmark'
import { listSaved, updateSaved, type SavedPage } from './savedApi'
import { useIdentity } from './useIdentity'
import { ExpiredSession } from './identityApi'

function link(page: number, sort: string) {
  return '/saved-jobs?page=' + page + '&sort=' + sort
}

export default function SavedJobs() {
  const { state, reload } = useIdentity(false)
  const [result, setResult] = useState<SavedPage | 'loading' | 'error' | 'expired'>('loading')
  const [revision, setRevision] = useState(0)
  const [notice, setNotice] = useState('')
  const query = new URLSearchParams(location.search)
  const sort = query.get('sort') === 'OLDEST' ? 'OLDEST' : 'NEWEST'
  const raw = query.get('page') ?? '0'
  const page = /^\d{1,6}$/.test(raw) && Number(raw) <= 100000 ? Number(raw) : 0
  const signedIn = typeof state === 'object' && state.session.authenticated
  useEffect(() => {
    document.title = 'Kaydedilen ilanlar · CareerRadar'
    setResult('loading')
    if (!signedIn) { setNotice(''); return }
    const controller = new AbortController()
    listSaved(page, sort, AbortSignal.any([controller.signal, AbortSignal.timeout(10000)]))
      .then(data => {
        if (controller.signal.aborted) return
        if (page > 0 && !data.items.length) location.replace(link(Math.max(0, data.totalPages - 1), sort))
        else setResult(data)
      }).catch(error => {
        if (!controller.signal.aborted) setResult(error instanceof ExpiredSession ? 'expired' : 'error')
      })
    return () => controller.abort()
  }, [page, sort, signedIn, revision, state])

  async function remove(id: string, title: string) {
    if (!signedIn) return
    try {
      await updateSaved(id, false, state.session.csrfToken)
      setNotice(title + ' kaydedilenlerden kaldırıldı.')
      setRevision(n => n + 1)
      document.getElementById('saved-title')?.focus({ preventScroll: true })
    } catch (error) {
      if (error instanceof ExpiredSession) setResult('expired')
      else throw error
    }
  }

  return <div className="dashboard saved">
    <a className="skip-link" href="#saved-title">İçeriğe geç</a>
    <Navigation current="saved-jobs" />
    <main>
      <h1 id="saved-title" tabIndex={-1}>Kaydedilen ilanlar<span>.</span></h1>
      <p>Kaydettiğin açık ilanlar burada görünür. İlanı kaydettiğinde başvuru gönderilmez.</p>
      <div className="saved-notice" role="status">{signedIn && notice}</div>
      {state === 'loading' ? <p role="status">Oturum kontrol ediliyor…</p>
        : state === 'error' || result === 'error' ? <div className="saved-empty" role="alert">Kayıtlar yüklenemedi.
          <button onClick={reload}>Tekrar dene</button></div>
        : !signedIn || result === 'expired' ? <div className="saved-empty">Kaydettiğin ilanları görmek için giriş yap.
          <a href="/login">Giriş yap <Icon name="arrow" /></a></div>
        : result === 'loading' ? <p role="status">Kaydedilen ilanlar yükleniyor…</p>
        : !result.items.length ? <section className="saved-empty">
          <BookmarkIcon /><h2>Gösterilecek kayıt yok</h2>
          <p>Tekrar incelemek istediğin ilanın yer imi simgesini seç.</p>
          <a href="/jobs">İlanları keşfet <Icon name="arrow" /></a></section>
        : <>
          <div className="saved-bar"><strong>{result.totalItems} ilan</strong>
            <label>Sıralama <select value={sort} onChange={e => location.assign(link(0, e.target.value))}>
              <option value="NEWEST">Son kaydedilen</option><option value="OLDEST">İlk kaydedilen</option>
            </select></label>
          </div>
          <ul>{result.items.map(({job, savedAt}) => {
            const title = job.title.replace(/^Demo — /, '')
            return <li key={job.id} className="saved-row">
              <div><span className="demo-label">{job.isDemo ? 'Demo ilanı' : 'Jobicy'}</span>
                <h2><a className="job-link" href={'/jobs/' + job.id + '?from=saved&page=' + page + '&sort=' + sort}>
                  {title}<Icon name="arrow" /></a></h2>
                <p>{[job.company, job.cityCode && (cityNames[job.cityCode] ?? job.cityCode), job.workMode && modes[job.workMode]].filter(Boolean).join(' · ')}</p>
              </div>
              <a className="track-link" href={'/applications?job=' + job.id}
                aria-label={'Takibe al · ' + title}>Takibe al <Icon name="arrow" /></a>
              <p className="saved-time">Kaydedildi <Timestamp value={savedAt} /></p>
              <Bookmark job={job} remove={() => remove(job.id, title)} />
            </li>
          })}</ul>
          {result.totalPages > 1 && <nav className="saved-pages" aria-label="Kayıt sayfaları">
            {page > 0 && <a href={link(page-1, sort)}>Önceki</a>}
            <span>Sayfa {page + 1} / {result.totalPages}</span>
            {page + 1 < result.totalPages && <a href={link(page+1, sort)}>Sonraki</a>}
          </nav>}
        </>}
    </main>
  </div>
}
