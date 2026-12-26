import { useEffect, useState } from 'react'
import { Icon, Navigation } from './AppShell'
import { useIdentity } from './useIdentity'
import './matches.css'

const groups = { JOBICY:'Gerçek ilanlar', MANUAL:'Elle eklediklerim', DEMO:'Demo' }
type Source = keyof typeof groups
export interface Match {
  source: Source
  id: string
  title: string
  company: string
  city: string | null
  relevant: boolean
  matching: string[]
  missing: string[]
  preferences: string[]
  differences: string[]
  satisfied: string[]
  failed: string[]
  verify: string[]
}

function Evidence({title,items}:{title:string,items:string[]}) {
  if (!items.length) return null
  return <div><h4>{title}</h4>
    <ul>{items.map(item=><li key={item}>{item}</li>)}</ul>
  </div>
}

export function Explanation({item}:{item:Match}) {
  return <div className="reason-grid">
    <section>
      <h3>Profil karşılaştırması</h3>
      <Evidence title="Örtüşen tercihler" items={item.preferences}/>
      <Evidence title="Farklı görünen tercihler" items={item.differences}/>
      {!item.preferences.length && !item.differences.length && <p>Karşılaştırılabilir tercih bilgisi yok.</p>}
      <Evidence title="Profilinde listelenmeyen teknolojiler" items={item.missing}/>
      {!!(item.matching.length || item.missing.length) && <p>Metinde geçen bir teknoloji zorunlu olmayabilir. Profilde yer almaması becerinin eksik olduğunu göstermez.</p>}
    </section>
    <section>
      <h3>İlan koşulları</h3>
      <Evidence title="Karşılanan bilgiler" items={item.satisfied}/>
      <Evidence title="Karşılanmayan şartlar" items={item.failed}/>
      <Evidence title="Kontrol et" items={item.verify}/>
    </section>
  </div>
}

export function MatchRow({item,first}:{item:Match,first:boolean}) {
  const live = item.source==='JOBICY'
  const label = item.failed.length ? 'Şart farkı var' : item.relevant ? 'Profilinle örtüşüyor' : 'İncelemeye açık'
  return <article className="match-row">
    <div className="match-line">
      <div><p className="match-org">{live?'Jobicy':item.source==='DEMO'?'Demo':'Elle eklendi'} · {item.company}
        {item.city && ' · '+item.city}{live && ' · Uzaktan'}</p>
        <h2><a href={live?'/jobs/'+item.id:'/applications?record='+item.id}>{item.title} <Icon name="arrow"/></a></h2>
      </div>
      <span className="match-label" data-alert={!!item.failed.length}>{label}</span>
    </div>
    {!!item.matching.length && <div className="match-skills">Ortak beceriler
      {item.matching.map(skill=><span key={skill}>{skill}</span>)}</div>}
    <details open={first}>
      <summary>Karşılaştırmayı incele</summary>
      <Explanation item={item}/>
    </details>
  </article>
}

export default function Matches() {
  const {state,reload} = useIdentity(true)
  const [source,select] = useState<Source>()
  const [data,setData] = useState<{owner:string, items:Match[]}>()
  const [error,fail] = useState('')
  const owner = typeof state==='object' ? state.account?.id : undefined
  useEffect(()=>{
    document.title='Sana Özel · CareerRadar'
    setData(undefined)
    fail('')
    if (!owner) return
    const controller=new AbortController()
    async function load(account:string) {
      const response = await fetch('/api/v1/me/matches',{credentials:'same-origin',cache:'no-store',redirect:'error',
        signal:AbortSignal.any([controller.signal,AbortSignal.timeout(12000)])})
      if (!response.ok) throw Error(String(response.status))
      const items:Match[] = await response.json()
      if (!controller.signal.aborted) setData({owner:account,items})
    }
    load(owner).catch(e=>{if(!controller.signal.aborted) fail(e.message)})
    return ()=>controller.abort()
  },[owner])
  const rows = data?.owner===owner ? data?.items : undefined
  const current = source ?? (rows?.some(i=>i.source==='JOBICY')?'JOBICY':'MANUAL')
  const items = rows?.filter(i=>i.source===current)
  return <div className="dashboard matches">
    <a href="#matches" className="skip-link">İçeriğe geç</a>
    <Navigation current="matches"/>
    <main id="matches" tabIndex={-1}>
      <header className="match-head">
        <div><h1>Sana <em>Özel</em><span>.</span></h1>
          <p>Profilinle örtüşen noktaları ve kontrol etmen gereken koşulları gör.</p></div>
        {owner && <a href="/profile">Profili düzenle <Icon name="arrow"/></a>}
      </header>
      {state==='expired' || ['401','403'].includes(error) ? <p className="match-note"><a href="/login">Karşılaştırmaların için giriş yap</a></p>
        : state==='error' || error ? <p role="alert" className="match-note">Karşılaştırmalar alınamadı. <button onClick={reload}>Tekrar dene</button></p>
        : !items || !rows ? <p role="status">Profilin karşılaştırılıyor…</p>
        : <>
          <div className="match-tabs" role="group" aria-label="Fırsat kaynağı">
            {(Object.keys(groups) as Source[]).map(key=><button key={key} aria-pressed={current===key}
              onClick={()=>select(key)}>{groups[key]} <span>{rows.filter(r=>r.source===key).length}</span></button>)}
          </div>
          <p className="match-caption" role="status">{current==='DEMO'?'Kurgusal örnekler. Gerçek fırsat sayılmaz.':
            current==='MANUAL'?'Planlanan ve süresi geçmemiş kişisel kayıtlar.':'Yerel katalogdaki aktif Jobicy ilanları.'}
            {' '}Bu karşılaştırma resmî uygunluk veya kabul garantisi vermez.</p>
          {items.length ? items.map((item,i)=><MatchRow item={item} key={item.id} first={i===0}/>)
            : <div className="match-note"><h2>{current==='JOBICY'?'Gösterilebilecek aktif gerçek ilan yok.':
              current==='DEMO'?'Planlanan demo kaydı yok.':'Henüz karşılaştırılacak kişisel kayıt yok.'}</h2>
              <a href="/applications">Başvurularımda kayıt oluştur <Icon name="arrow"/></a></div>}
        </>}
    </main>
  </div>
}
