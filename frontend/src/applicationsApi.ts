import { ExpiredSession } from './identityApi'

export const labels = {
  PLANNED: 'Planlanan', APPLIED: 'Başvuruldu', INTERVIEW: 'Görüşme',
  OFFER: 'Teklif', REJECTED: 'Olumsuz', WITHDRAWN: 'Geri çekildi',
}
export type Status = keyof typeof labels
export const statuses = Object.keys(labels) as Status[]
export type Draft = {
  recruitment?: Recruitment,
  company: string, position: string, city: string | null, officialUrl: string | null,
  deadline: string | null, appliedOn: string | null, interviewOn: string | null, notes: string | null,
  status: Status, jobId: string | null, demo: boolean,
}
export type Entry = Draft & { id: string, version: number, updatedAt: string }
export type Board = { items: Entry[], counts: Record<Status, number>, demoCount: number }
export type Change = { status: Status, changedAt: string }
export type Seed = { demo: boolean, jobId: string, position: string, company: string, cityCode: string | null }
export const empty: Draft = { company: '', position: '', city: '', officialUrl: '', deadline: '', appliedOn: '',
  interviewOn: '', notes: '', status: 'PLANNED', jobId: null, demo: false }

export async function applicationRequest<T>(path: string, options?: {
  method: 'POST'|'PUT'|'PATCH'|'DELETE', csrf: string, body?: unknown
}, signal?: AbortSignal): Promise<T> {
  const response = await fetch('/api/v1/me/applications' + path, {
    cache: 'no-store', credentials: 'same-origin', redirect: 'error',
    signal: signal ? AbortSignal.any([signal, AbortSignal.timeout(10000)]) : AbortSignal.timeout(10000),
    ...(options && { method: options.method, headers: { 'Content-Type': 'application/json', 'X-CSRF-TOKEN': options.csrf },
      body: JSON.stringify(options.body) }),
  })
  if (response.status === 401 || response.status === 403) throw new ExpiredSession()
  if (response.status === 409) throw new Error('Bu kayıt zaten var veya başka bir sekmede değişti. Listeyi yenileyip tekrar dene.')
  if (response.status === 404) throw new Error('Kayıt bulunamadı veya ilan artık erişilebilir değil.')
  if (response.status === 400) throw new Error('Alanları kontrol et. Tarihler geçerli, bağlantı HTTPS olmalı.')
  if (!response.ok) throw new Error('İşlem doğrulanamadı. Bağlantını kontrol edip tekrar dene.')
  return response.status === 204 ? undefined as T : response.json()
}

export function today() {
  return new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Istanbul' }).format(new Date())
}

export function dueIn(item: Draft, now: string) {
  if (item.status !== 'PLANNED' || !item.deadline) return null
  return (Date.parse(item.deadline) - Date.parse(now)) / 86400000
}

export function matches(item: Draft, search: string, status: string, source: string) {
  return (!status || item.status === status) && (!source || item.demo === (source === 'demo'))
    && [item.company,item.position,item.city].some(text =>
      text?.toLocaleLowerCase('tr').includes(search.trim().toLocaleLowerCase('tr')))
}

export const categories = { PUBLIC:'Kamu ve belediye', BANK:'Bankacılık', DEFENSE:'Savunma sanayii', PRIVATE:'Özel sektör' }
export type Recruitment = Partial<{
  category: keyof typeof categories | null
  applicationUrl: string | null
  quota: number | null
  employmentType: string | null
  recruitmentType: string | null
  opensOn: string | null
  deadlineTime: string | null
  examOn: string | null
  kpssType: string | null
  kpssYear: number | null
  minimumScore: number | null
  education: string | null
  degrees: string | null
  codes: string | null
  requirements: string | null
  documents: string | null
  remindWeek: boolean
  remindThree: boolean
  remindOne: boolean
}>

export function origin(item: Draft) {
  return item.demo ? 'Demo' : item.jobId ? 'Katalog · Jobicy' : 'Elle eklendi'
}

export function eventsFor(items: Entry[]) {
  return items.flatMap(item => {
    const r = item.recruitment
    return [
      { label:'Başvuru açılışı', day:r?.opensOn },
      { label:'Son başvuru', day:item.deadline, time:r?.deadlineTime },
      { label:'Başvuru', day:item.appliedOn },
      { label:'Sınav', day:r?.examOn },
      { label:'Görüşme', day:item.interviewOn },
    ].flatMap(e => e.day ? [{ ...e, day:e.day, item }] : [])
  }).sort((a,b) => a.day.localeCompare(b.day) || (a.time ?? '99').localeCompare(b.time ?? '99'))
}

export function hasClosed(item:Draft,instant:Date) {
  if (!item.deadline) return false
  const day = new Intl.DateTimeFormat('sv-SE',{timeZone:'Europe/Istanbul'}).format(instant)
  if (item.deadline !== day) return item.deadline < day
  const time = item.recruitment?.deadlineTime
  return !!time && time <= new Intl.DateTimeFormat('tr-TR',{
    hour:'2-digit',minute:'2-digit',hourCycle:'h23',timeZone:'Europe/Istanbul',
  }).format(instant)
}
