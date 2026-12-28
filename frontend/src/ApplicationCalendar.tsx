import { useState } from 'react'
import { eventsFor, hasClosed, labels, origin, today, type Entry } from './applicationsApi'

const monthName = new Intl.DateTimeFormat('tr-TR',{year:'numeric',month:'long',timeZone:'UTC'})
const weekday = new Intl.DateTimeFormat('tr-TR',{weekday:'short',timeZone:'UTC'})

export function ApplicationCalendar({items,edit,busy}:{items:Entry[],edit:(item:Entry)=>void,busy:boolean}) {
  const now = today()
  const events = eventsFor(items)
  const [month,setMonth] = useState(now.slice(0,7))
  const [selected,select] = useState('')
  const start = new Date(month+'-01T00:00:00Z')
  const offset = (start.getUTCDay()+6)%7
  function move(n:number) {
    const next = new Date(start)
    next.setUTCMonth(start.getUTCMonth()+n)
    go(next.toISOString().slice(0,7))
  }
  function go(value:string) { setMonth(value); select('') }
  const days = new Date(Date.UTC(start.getUTCFullYear(),start.getUTCMonth()+1,0)).getUTCDate()
  const current = events.filter(e=>e.day.startsWith(month))
  const visible = current.filter(e=>!selected || e.day===selected)
  const upcoming = events.find(e=>!hasClosed(e.item,new Date()) && e.item.status==='PLANNED' && e.label==='Son başvuru')
  return <section className="career-calendar" aria-label="Başvuru takvimi">
    <div className="month-panel">
      <header><h2 aria-live="polite">{monthName.format(start)}</h2>
        <button onClick={()=>move(-1)} aria-label="Önceki ay">‹</button>
        <button onClick={()=>go(now.slice(0,7))}>Bugün</button>
        <button onClick={()=>move(1)} aria-label="Sonraki ay">›</button></header>
      <div className="month-grid">
        {['Pzt','Sal','Çar','Per','Cum','Cmt','Paz'].map(w=><span key={w}>{w}</span>)}
        {Array.from({length:days},(_,i)=>{
          const day = month+'-'+String(i+1).padStart(2,'0')
          const count = current.filter(e=>e.day===day).length
          return <button key={day} style={i===0?{gridColumnStart:offset+1}:undefined}
            aria-current={day===now?'date':undefined} aria-pressed={selected===day} disabled={!count}
            aria-label={i+1+' '+monthName.format(start)+', '+count+' etkinlik'}
            onClick={()=>select(day===selected?'':day)}>{i+1}{count>0 && <small>{count}</small>}</button>
        })}
      </div>
      {upcoming && <button className="next-event" onClick={()=>{go(upcoming.day.slice(0,7)); select(upcoming.day)}}>
        En yakın son başvuru · {upcoming.day.split('-').reverse().join('.')}{upcoming.time && ' · '+upcoming.time}
        <strong>{upcoming.item.position}</strong></button>}
    </div>
    <div className="agenda">
      <header><h2 aria-live="polite">{selected?'Günün programı':'Ayın programı'} · {visible.length}</h2>
        {selected && <button onClick={()=>select('')}>Tüm ay</button>}</header>
      {!visible.length && <p>Bu ay için kayıtlı tarih yok.</p>}
      {visible.map(e=><button key={e.item.id+e.label} disabled={busy} onClick={()=>edit(e.item)}>
        <time dateTime={e.day}>{e.day.slice(-2)}<small>{weekday.format(new Date(e.day))}</small></time>
        <span>{e.label}{e.time && ' · '+e.time} · {origin(e.item)}
          <strong>{e.item.position}</strong>{e.item.company} · {labels[e.item.status]}</span>
      </button>)}
      <p>Saatler Türkiye saatidir. Saati belirtilmeyen kayıtlar yalnızca günü gösterir.</p>
    </div>
  </section>
}
