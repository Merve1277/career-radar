import { useEffect, useState } from 'react'
import { Navigation, Timestamp } from './AppShell'
import { useIdentity } from './useIdentity'
import { inbox, markRead, monitoring, setPreference, type Inbox, type Sync } from './monitoringApi'
import './dashboard.css'
import './monitoring.css'

const freshness = { EMPTY: 'Henüz eşitlenmedi', RECENT: 'Son kontrol güncel', STALE: 'Kontrol gecikti' }

export function SyncSummary({ data }: { data: Sync }) {
  return <section className="sync-strip" aria-label="Jobicy eşitlemesi">
    <div><strong>Jobicy</strong><span>{data.lastStatus === 'FAILED' ? 'Son deneme başarısız'
      : data.lastStatus === 'RUNNING' ? 'Eşitleniyor' : freshness[data.freshness]}</span></div>
    <div>Son başarılı aktarım<strong>{data.lastSuccess ? <Timestamp value={data.lastSuccess} /> : 'Henüz yok'}</strong></div>
    <div>Sonraki eşitleme<strong>{!data.enabled ? 'Otomatik izleme kapalı'
      : data.nextRun ? <Timestamp value={data.nextRun} /> : 'Zamanlama bekleniyor'}</strong></div>
    {data.lastStatus === 'SUCCESS' && <p>Son kontrolde {data.discovered} yeni, {data.updated} güncellenen ilan
      <span> · {data.active} aktif · {data.closed} kapalı · {data.unknown} belirsiz</span></p>}
  </section>
}

export function SyncPanel() {
  const [data,set] = useState<Sync | null>()
  useEffect(() => {
    const c = new AbortController()
    const load = () => { if (!document.hidden) monitoring(c.signal).then(set).catch(() => set(null)) }
    load()
    const timer = setInterval(load, 60000)
    document.addEventListener('visibilitychange',load)
    return () => { clearInterval(timer); document.removeEventListener('visibilitychange',load); c.abort() }
  },[])
  return data ? <SyncSummary data={data} /> : data === null ? <p role="status">Eşitleme bilgisi alınamadı.</p> : null
}

const status = { DEADLINE:'Son başvuru', EXAM:'Sınav', INTERVIEW:'Görüşme', ACTIVE:'Açık', CLOSED:'Kapalı', UNKNOWN:'Durumu belirsiz', EXPIRED:'Süresi doldu' }

export default function Notifications() {
  const {state,reload} = useIdentity(true)
  const [page,setPage] = useState(0)
  const [data,set] = useState<Inbox>()
  const [pending,busy] = useState(false)
  const [error,fail] = useState('')
  const [revision,refresh] = useState(0)
  const session = typeof state === 'object' ? state.session : null
  useEffect(() => {
    document.title = 'Bildirimler · CareerRadar'
    if (!session) { set(undefined); return }
    const controller = new AbortController()
    const load = () => inbox(page,controller.signal).then(value => {
      if (!controller.signal.aborted) { set(value); fail(''); window.dispatchEvent(new Event('inbox-change')) }
    }).catch(e => { if (!controller.signal.aborted) fail(e.message) })
    void load()
    const timer = setInterval(() => { if (!document.hidden) void load() },60000)
    return () => { clearInterval(timer); controller.abort() }
  }, [session,page,revision])
  async function change(action: Promise<void>) {
    busy(true)
    try { await action; refresh(n => n+1) }
    catch (e) { fail(e instanceof Error ? e.message : 'error') }
    finally { busy(false) }
  }
  function go(next: number) { set(undefined); setPage(next) }
  const expired = state === 'expired' || ['401','403'].includes(error)
  return <div className="dashboard inbox"><a className="skip-link" href="#inbox">İçeriğe geç</a>
    <Navigation current="notifications" />
    <main id="inbox" tabIndex={-1}><h1>Bildirimler</h1>
      {expired ? <p className="notice"><a href="/login">Bildirimlerin için giriş yap</a></p>
        : error === '404' ? <p className="notice">Yerel gerçek ilan kataloğu kapalı.</p>
        : error || state === 'error' ? <div role="alert" className="notice">Bildirimler güncellenemedi.
          <button onClick={() => { fail(''); reload() }}>Tekrar dene</button></div>
        : !data || !session ? <p role="status" className="notice">Bildirimler yükleniyor…</p>
        : <>
          {data.catalogEnabled && <><div className="preference"><div><h2>Yeni ilan bildirimleri</h2>
            <p>Jobicy’de yeni yayımlanan ilanları burada gör. E-posta gönderilmez.</p>
            {data.enabled && data.baseline && <p>Başlangıç <Timestamp value={data.baseline} /></p>}</div>
            <label><input type="checkbox" checked={data.enabled} disabled={pending}
              aria-label="Yeni ilan bildirimleri" onChange={e => void change(setPreference(e.target.checked,session.csrfToken))} />
              {data.enabled ? 'Açık' : 'Kapalı'}</label>
          </div>
          {data.enabled && <div className="preference"><div><h2>Yalnızca ilgili fırsatlar</h2>
            <p>Hedef rolünle veya bir becerinle örtüşen yeni ilanlar için bildirim al. Profilin boşsa bildirim gelmez.
              Diğer ilanlar <a href="/matches">Sana Özel</a> sayfasında kalır.</p></div>
            <label><input type="checkbox" aria-label="Yalnızca ilgili fırsatlar" checked={data.relevantOnly}
              disabled={pending} onChange={e=>void change(setPreference(true,session.csrfToken,e.target.checked))}/>
              {data.relevantOnly?'Açık':'Kapalı'}</label></div>}
          <SyncPanel /></>}
          <div className="dashboard-heading"><h2 aria-live="polite">Geçmiş · {data.unread} okunmamış</h2>
            <button onClick={() => refresh(n=>n+1)}>Yenile</button></div>
          {!data.items.length && <p className="notice">{data.enabled
            ? 'Henüz yeni ilan yok. Önceki ilanlar bildirim oluşturmaz.'
            : 'Henüz bildirimin yok. Başvurularım sayfasından hatırlatma seçebilirsin.'}</p>}
          <ul>{data.items.map(item => <li className="opportunity" key={item.id} data-read={item.read}>
            <div><p>{item.applicationId ? (item.demo?'Demo · ':'')+status[item.availability]+' · '+item.eventDate?.split('-').reverse().join('.')+(item.deadlineTime?' '+item.deadlineTime:'')+' · '+item.leadDays+' gün önceden bildirim' : 'Jobicy · '+status[item.availability]} · <Timestamp value={item.createdAt} /></p>
              <h3>{item.applicationId ? <a href={'/applications?record='+item.applicationId}>{item.title}</a> : item.availability === 'ACTIVE' ? <a href={'/jobs/'+item.jobId+'?from=notifications'}>{item.title}</a> : item.title}</h3>
              <p>{item.company}</p></div>
            {item.read ? <span>Okundu</span> : <button disabled={pending}
              aria-label={'Okundu işaretle · '+item.title} onClick={()=>void change(markRead(item.id,session.csrfToken))}>Okundu işaretle</button>}
          </li>)}</ul>
          {(page>0 || data.hasMore) && <nav className="pages" aria-label="Bildirim sayfaları">
            <button disabled={!page} onClick={()=>go(page-1)}>Önceki</button>{page+1}
            <button disabled={!data.hasMore} onClick={()=>go(page+1)}>Sonraki</button></nav>}
        </>}
    </main></div>
}
