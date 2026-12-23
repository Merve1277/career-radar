import { ApplicationCalendar } from './ApplicationCalendar'
import { categories, origin, hasClosed } from './applicationsApi'
import { useEffect, useRef, useState } from 'react'
import { Navigation, cityNames, Icon } from './AppShell'
import { ApplicationEditor, StatusOptions, type Editor } from './ApplicationEditor'
import { applicationRequest, dueIn, empty, labels, matches, statuses, today,
  type Board, type Change, type Entry, type Seed, type Status } from './applicationsApi'
import { ExpiredSession, readAccount, readSession } from './identityApi'
import './applications.css'

const format = new Intl.DateTimeFormat('tr-TR', { day:'numeric', month:'short', year:'numeric', timeZone:'UTC' })
function date(iso: string) { return format.format(new Date(iso)) }

function ApplicationCard({ item, edit, move, busy }: {
  item: Entry, edit: () => void, move: (status: Status) => void, busy: boolean
}) {
  const days = dueIn(item, today())
  return <article className="opportunity" data-status={item.status}>
    <div className="opportunity-copy">
      <div><span className={item.demo?"demo-label":"entry-source"}>{origin(item)}</span><span>{item.company}</span></div>
      <h3><button onClick={edit} disabled={busy} title="Kaydı düzenle">{item.position}</button></h3>
      <p>{[item.city,item.recruitment?.category && categories[item.recruitment.category],
        item.recruitment?.quota && item.recruitment.quota+' kontenjan'].filter(Boolean).join(' · ')}</p>
    </div>
    <div className="milestones">
      {days !== null && item.deadline && <span data-urgent={days <= 7}>
        {hasClosed(item,new Date()) ? 'Süre doldu' : days === 0 ? 'Son gün' : days <= 7 ? days + ' gün kaldı' : 'Son başvuru'} · {date(item.deadline)} {item.recruitment?.deadlineTime}</span>}
      {item.recruitment?.examOn && <span>Sınav · {date(item.recruitment.examOn)}</span>}
      {item.status === 'INTERVIEW' && item.interviewOn && <span>Görüşme · {date(item.interviewOn)}</span>}
      {item.appliedOn && <span>Başvuru · {date(item.appliedOn)}</span>}
    </div>
    <div className="opportunity-actions">
      <select disabled={busy} aria-label={item.position + ' durumu'} value={item.status}
        onChange={event => move(event.target.value as Status)}><StatusOptions /></select>
      <button disabled={busy} onClick={edit} aria-label={'Düzenle · ' + item.position} title="Düzenle">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true">
          <path d="m4 16 13-13 4 4-13 13-5 1zM14 6l4 4" /></svg></button>
    </div>
  </article>
}

export default function Applications() {
  const [,tick] = useState(0)
  useEffect(()=>{
    const timer = window.setInterval(()=>tick(n=>n+1),30000)
    return ()=>clearInterval(timer)
  },[])
  const [board,setBoard] = useState<Board>()
  const [editor,setEditor] = useState<Editor>()
  const [error,setError] = useState('')
  const [expired,setExpired] = useState(false)
  const [notice,setNotice] = useState('')
  const [busy,setBusy] = useState(false)
  const [revision,setRevision] = useState(0)
  const [search,setSearch] = useState('')
  const [status,setStatus] = useState('')
  const [source,setSource] = useState('')
  const [calendar,setCalendar] = useState(location.hash==='#calendar')
  const [list,setList] = useState(() => window.matchMedia('(max-width: 760px)').matches)
  const csrf = useRef('')
  const owner = useRef('')
  const job = new URLSearchParams(location.search).get('job')
  function expire() {
    csrf.current = ''
    owner.current = ''
    setExpired(true)
    setEditor(undefined)
    setBoard(undefined)
    setNotice('')
  }
  function fail(cause: unknown) {
    if (cause instanceof ExpiredSession) expire()
    else setError(cause instanceof TypeError || cause instanceof DOMException
      ? 'Bağlantı kurulamadı. Tekrar dene.' : (cause as Error).message)
  }
  function refresh() {
    setError('')
    setRevision(n => n + 1)
  }
  function close(message?: string) {
    setEditor(undefined)
    if (job) history.replaceState(null,'','/applications')
    if (message) { setNotice(message); refresh() }
  }
  useEffect(() => {
    document.title = 'Başvurularım · CareerRadar'
    const controller = new AbortController()
    const signal = AbortSignal.any([controller.signal, AbortSignal.timeout(12000)])
    let timer: number
    async function load() {
      const session = await readSession(signal)
      if (!session.authenticated) throw new ExpiredSession()
      const account = await readAccount(signal)
      if (owner.current && owner.current !== account.id) throw new ExpiredSession()
      const data = await applicationRequest<Board>('', undefined, signal)
      if (controller.signal.aborted) return
      owner.current = account.id
      csrf.current = session.csrfToken
      setBoard(data)
      const target = new URLSearchParams(location.search).get('record')
      if (target) {
        history.replaceState(null,'','/applications')
        const item = data.items.find(entry=>entry.id===target)
        if (item) void act(item)
        else setNotice('Takip kaydı bulunamadı.')
      }
      timer = window.setTimeout(expire, session.timeoutSeconds * 1000)
      if (job) {
        const existing = data.items.find(item => item.jobId === job)
        if (existing) {
          setNotice('Bu ilan zaten takipte.')
          setSearch(existing.position)
          history.replaceState(null,'','/applications')
          return
        }
        const seed = await applicationRequest<Seed>('/seed/' + encodeURIComponent(job), undefined, signal)
        if (!controller.signal.aborted && owner.current) setEditor({ draft: { ...empty, demo:seed.demo, jobId:seed.jobId, company:seed.company,
          position:seed.position, city:seed.cityCode ? cityNames[seed.cityCode] ?? seed.cityCode : '' }, history:[] })
      }
    }
    void load().catch(cause => { if (!controller.signal.aborted) fail(cause) })
    async function check() {
      if (document.hidden || !owner.current) return
      try {
        if ((await readAccount(AbortSignal.timeout(10000))).id !== owner.current) expire()
      } catch (cause) { fail(cause) }
    }
    function restore(e: PageTransitionEvent) { if (e.persisted) void check() }
    document.addEventListener('visibilitychange',check)
    window.addEventListener('pageshow',restore)
    return () => {
      clearTimeout(timer)
      controller.abort()
      document.removeEventListener('visibilitychange',check)
      window.removeEventListener('pageshow',restore)
    }
  }, [revision])

  async function act(item: Entry, next?: Status) {
    setBusy(true)
    setNotice('')
    setError('')
    try {
      if (next) {
        await applicationRequest('/' + item.id + '/status', { method:'PATCH', csrf:csrf.current,
          body:{ status:next, version:item.version } })
        setNotice(item.position + ' · ' + labels[next])
        refresh()
      } else {
        const data = await applicationRequest<{record:Entry,history:Change[]}>('/' + item.id)
        const {id,version,updatedAt:_,...draft} = data.record
        if (owner.current) setEditor({id,version,draft,history:data.history})
      }
    } catch (cause) { fail(cause) }
    finally { setBusy(false) }
  }

  const items = board?.items.filter(item => matches(item,search,status,source)) ?? []
  const card = (item: Entry) => <ApplicationCard key={item.id} item={item} busy={busy}
    edit={() => void act(item)} move={next => void act(item,next)} />
  return <div className="dashboard tracker">
    <a className="skip-link" href="#applications">İçeriğe geç</a>
    <Navigation current="applications" />
    <main id="applications" tabIndex={-1}>
      <header className="tracker-head"><div><h1>Başvurularım<span>.</span></h1>
        <p>Kendi kayıtlarını yönet. Buradan başvuru gönderilmez.</p></div>
        {board && <button className="primary" onClick={() => setEditor({draft:empty,history:[]})}>＋ Yeni kayıt</button>}
      </header>
      {expired ? <p className="tracker-info">Kayıtlarını görmek için <a href="/login">giriş yap.</a></p> : <>
        {error && <div className="tracker-info" role="alert">{error} <button onClick={refresh}>Yenile</button>
          {job && <a href="/saved-jobs">Kaydedilenlere dön</a>}</div>}
        {notice && <p role="status" className="tracker-info">{notice}</p>}
        {!board && !error && <p role="status">Kayıtlar yükleniyor…</p>}
        {board && <>
          <div className="tracker-summary">
            <span><strong>{board.items.length - board.demoCount}</strong> kişisel kayıt</span>
            <span><strong>{board.counts.INTERVIEW}</strong> görüşme aşamasında</span>
            <span><strong>{board.counts.OFFER}</strong> teklif</span>
            {board.demoCount > 0 && <span>{board.demoCount} demo istatistiklere dahil değil</span>}
          </div>
          {!board.items.length ? <section className="tracker-empty"><h2>Henüz takip kaydın yok</h2>
            <p>Bir fırsatı elle ekleyebilir veya kaydettiğin ilanlardan birini seçebilirsin.</p>
            <a href="/saved-jobs">Kaydedilen ilanlara git <Icon name="arrow" /></a></section> : <>
            <div className="tracker-tools">
              <label><Icon name="search" /><input type="search" aria-label="Kayıtlarda ara" placeholder="Kurum, pozisyon veya şehir"
                value={search} onChange={e => setSearch(e.target.value)} /></label>
              <select aria-label="Durum filtresi" value={status} onChange={e => setStatus(e.target.value)}>
                <option value="">Tüm durumlar</option><StatusOptions /></select>
              <select aria-label="Kayıt türü" value={source} onChange={e => setSource(e.target.value)}>
                <option value="">Tüm kayıtlar</option><option value="personal">Kişisel</option><option value="demo">Demo</option>
              </select>
              <div role="group" aria-label="Görünüm">
                <button aria-pressed={!calendar && !list} onClick={() => {setCalendar(false);setList(false)}}><Icon name="board" />Pano</button>
                <button aria-pressed={!calendar && list} onClick={() => {setCalendar(false);setList(true)}}><Icon name="filters" />Liste</button>
                <button aria-pressed={calendar} onClick={()=>setCalendar(true)}>Takvim</button>
              </div>
            </div>
            {!items.length ? <p className="tracker-info">Eşleşen kayıt yok. <button onClick={() => {
              setSearch(''); setStatus(''); setSource('')
            }}>Filtreleri temizle</button></p>
              : calendar ? <ApplicationCalendar items={items} busy={busy} edit={item=>void act(item)}/>
              : list ? <div className="tracker-list">{items.map(card)}</div>
              : <div className="tracker-board">{statuses.filter(key => !status || key === status).map(key => {
                const group = items.filter(item => item.status === key)
                return <section key={key} data-status={key}>
                  <h2>{labels[key]} <span>{group.length}</span></h2>
                  {group.length ? group.map(card) : <p>Henüz kayıt yok</p>}
                </section>
              })}</div>}
          </>}
          {editor && <ApplicationEditor editor={editor} csrf={csrf.current} close={close} expired={expire} />}
        </>}
      </>}
    </main>
  </div>
}
