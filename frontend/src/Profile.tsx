import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Icon, Navigation, levels, modes } from './AppShell'
import { employment } from './jobsApi'
import { ExpiredSession, readAccount, readSession } from './identityApi'
import { addTag, InvalidProfile, profileRequest, type CareerProfile } from './profileApi'
import './profile.css'

const education = { HIGH_SCHOOL: 'Lise', ASSOCIATE: 'Ön lisans', BACHELOR: 'Lisans', MASTER: 'Yüksek lisans', DOCTORATE: 'Doktora' }
const cities = 'Adana Adıyaman Afyonkarahisar Ağrı Amasya Ankara Antalya Artvin Aydın Balıkesir Bilecik Bingöl Bitlis Bolu Burdur Bursa Çanakkale Çankırı Çorum Denizli Diyarbakır Edirne Elazığ Erzincan Erzurum Eskişehir Gaziantep Giresun Gümüşhane Hakkâri Hatay Isparta Mersin İstanbul İzmir Kars Kastamonu Kayseri Kırklareli Kırşehir Kocaeli Konya Kütahya Malatya Manisa Kahramanmaraş Mardin Muğla Muş Nevşehir Niğde Ordu Rize Sakarya Samsun Siirt Sinop Sivas Tekirdağ Tokat Trabzon Tunceli Şanlıurfa Uşak Van Yozgat Zonguldak Aksaray Bayburt Karaman Kırıkkale Batman Şırnak Bartın Ardahan Iğdır Yalova Karabük Kilis Osmaniye Düzce'.split(' ')
const cityOptions = cities.map((name, i) => [String(i + 1).padStart(2, '0'), name]).sort((a,b) => a[1].localeCompare(b[1], 'tr'))
const tagFields = ['skills', 'roles', 'industries', 'languageExams', 'qualificationCodes'] as const
type TagField = typeof tagFields[number]
const emptyInputs = { skills: '', roles: '', industries: '', languageExams:'', qualificationCodes:'' }

export default function Profile() {
  const timeout = useRef(0)
  const owner = useRef('')
  const [initial, setInitial] = useState<CareerProfile>()
  const [draft, setDraft] = useState<CareerProfile>()
  const [input, setInput] = useState(emptyInputs)
  const [csrf, setCsrf] = useState('')
  const [status, setStatus] = useState<'loading'|'ready'|'expired'|'error'|'saving'>('loading')
  const [message, setMessage] = useState('')
  const dirty = JSON.stringify(initial) !== JSON.stringify(draft) || Object.values(input).some(Boolean)

  useEffect(() => {
    document.title = 'Kariyer profilim · CareerRadar'
    const controller = new AbortController()
    const signal = AbortSignal.any([controller.signal, AbortSignal.timeout(10000)])

    async function load() {
      try {
        const session = await readSession(signal)
        if (!session.authenticated) throw new ExpiredSession()
        const account = await readAccount(signal)
        const profile = await profileRequest(signal)
        if (controller.signal.aborted) return
        owner.current = account.id
        setCsrf(session.csrfToken)
        setInitial(profile)
        setDraft(profile)
        setStatus('ready')
        timeout.current = session.timeoutSeconds * 1000
      } catch (error) {
        if (!controller.signal.aborted) setStatus(error instanceof ExpiredSession ? 'expired' : 'error')
      }
    }
    async function checkOwner() {
      if (document.hidden || !owner.current) return
      try {
        const account = await readAccount(AbortSignal.timeout(10000))
        if (account.id !== owner.current) expire()
      } catch (error) {
        if (error instanceof ExpiredSession) expire()
        else setMessage("Oturum doğrulanamadı. Bağlantını kontrol et.")
      }
    }
    document.addEventListener('visibilitychange', checkOwner)
    function restore(e: PageTransitionEvent) { if (e.persisted) expire() }
    void load()
    window.addEventListener('pageshow', restore)
    return () => { controller.abort(); document.removeEventListener('visibilitychange', checkOwner); window.removeEventListener('pageshow', restore) }
  }, [])

  function expire() {
    owner.current = ''
    setStatus('expired')
    setCsrf('')
    setDraft(undefined)
    setInitial(undefined)
    setInput(emptyInputs)
  }

  useEffect(() => {
    if (status !== 'ready') return
    const timer = window.setTimeout(expire, timeout.current)
    return () => clearTimeout(timer)
  }, [status])

  useEffect(() => {
    function warn(e: BeforeUnloadEvent) { e.preventDefault(); e.returnValue = true }
    if (dirty) window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [dirty])

  function change(patch: Partial<CareerProfile>) {
    setMessage('')
    setDraft(current => current && { ...current, ...patch })
  }
  function add(key: TagField) {
    if (!draft) return
    try {
      const tags = addTag(draft[key], input[key], key === 'skills')
      change({ [key]: tags })
      setInput({ ...input, [key]: '' })
      if (tags === draft[key]) setMessage('Bu değer zaten ekli.')
    } catch { setMessage('Geçerli bir değer gir ve alan sınırını kontrol et.') }
  }
  async function save(event: FormEvent) {
    event.preventDefault()
    if (!draft || !dirty || status !== 'ready') return
    if (draft.kpssScore && (!/^[0-9]{1,3}([.,][0-9]{1,10})?$/.test(draft.kpssScore) ||
        Number(draft.kpssScore.replace(',','.'))>100)) {
      setMessage('KPSS puanı 0 ile 100 arasında olmalı.')
      return
    }
    setStatus('saving')
    setMessage('')
    try {
      const profile = { ...draft }
      for (const key of tagFields) if (input[key].trim()) profile[key] = addTag(profile[key], input[key], key === 'skills')
      const saved = await profileRequest(AbortSignal.timeout(10000), { profile, csrf })
      if (!owner.current) return
      setInitial(saved)
      setDraft(saved)
      setInput(emptyInputs)
      setMessage('Profilin kaydedildi.')
    } catch (error) {
      if (!owner.current) return
      if (error instanceof ExpiredSession) {
        expire()
        return
      }
      setMessage(error instanceof InvalidProfile ? 'Alan sınırlarını kontrol et. < ve > kullanma.' : 'Kayıt doğrulanamadı. Tekrar dene.')
    }
    setStatus('ready')
  }
  function chips(key: TagField | 'cities') {
    return <div className="tags">{draft?.[key].map(item => {
      const name = key === 'cities' ? cities[Number(item)-1] : item
      return <button type="button" key={item} aria-label={name + ' kaldır'}
        onClick={() => change({ [key]: draft[key].filter(t => t !== item) })}>{name} <span aria-hidden="true">×</span></button>
    })}</div>
  }
  function tags(key: TagField, label: string, hint: string) {
    return <div className="wide"><label htmlFor={key}>{label} <small>En fazla {key === 'skills' ? 30 : 10}</small></label>
      <div className="tag-entry"><input id={key} placeholder={hint} maxLength={80} value={input[key]}
        onChange={e => { setInput({ ...input, [key]: e.target.value }); setMessage('') }}
        onKeyDown={e => { if (e.key === 'Enter' && !e.nativeEvent.isComposing) { e.preventDefault(); add(key) } }} />
        <button type="button" aria-label={label + ' ekle'} disabled={!input[key].trim()} onClick={() => add(key)}>Ekle</button></div>
      {chips(key)}</div>
  }
  function choices(key: 'employmentTypes'|'workModes', title: string, options: Record<string,string>) {
    return <fieldset className="wide"><legend>{title}</legend><div className="choices">
      {Object.entries(options).map(([code,label]) => {
        const selected = draft?.[key] ?? []
        return <label key={code}><input type="checkbox" checked={selected.includes(code)}
          onChange={e => change({ [key]: e.target.checked ? [...selected, code] : selected.filter(v => v !== code) })} />{label}</label>
      })}</div></fieldset>
  }
  return <div className="dashboard">
    <a href="#profile" className="skip-link">İçeriğe geç</a>
    <Navigation current="account" />
    <main id="profile" className="profile" tabIndex={-1}>
      <a href="/account"><Icon name="back" /> Hesabım</a>
      <h1>Kariyer profilim<span>.</span></h1>
      {status === 'expired' ? <div role="alert">Oturum açık değil. Kaydedilmemiş bilgiler korunmadı. <a href="/login">Giriş yap</a></div>
        : status === 'error' ? <div role="alert">Profil yüklenemedi. <a href="/profile">Tekrar dene</a></div>
        : !draft ? <p role="status">Profil yükleniyor…</p> :
        <form onSubmit={save}>
          <p>Tüm alanlar isteğe bağlı. {initial && Object.values(initial).every(value => !value.length) ? 'İstersen yalnızca becerilerini ekleyerek başla.' : 'Bilgilerini yalnızca sen görebilirsin.'}</p>
          <fieldset disabled={status === 'saving'}>
            <section><h2>Hakkımda</h2><div className="profile-fields">
              <label>Görünen ad<input maxLength={80} value={draft.displayName} onChange={e => change({displayName:e.target.value})} /></label>
              <label>Mesleki unvan<input maxLength={120} value={draft.title} onChange={e => change({title:e.target.value})} /></label>
              <label className="wide">Kısa tanıtım <small>{draft.summary.length}/600</small>
                <textarea rows={3} maxLength={600} value={draft.summary} onChange={e => change({summary:e.target.value})} /></label>
              <label>Eğitim seviyesi<select value={draft.education} onChange={e => change({education:e.target.value})}>
                <option value="">Belirtilmedi</option>{Object.entries(education).map(([k,v]) => <option key={k} value={k}>{v}</option>)}</select></label>
              <label>Deneyim seviyesi<select value={draft.experience} onChange={e => change({experience:e.target.value})}>
                <option value="">Belirtilmedi</option>{Object.entries(levels).map(([k,v]) => <option key={k} value={k}>{v}</option>)}</select></label>
            </div></section>
            <section><h2>Diploma ve sınavlar</h2><div className="profile-fields">
              <label className="wide">Mezun olunan bölüm<input maxLength={160} value={draft.degree}
                onChange={e=>change({degree:e.target.value})}/></label>
              <label>KPSS puan türü<input maxLength={32} placeholder="Örn. P3" value={draft.kpssType}
                onChange={e=>change({kpssType:e.target.value})}/></label>
              <label>KPSS yılı<input inputMode="numeric" pattern="[2-9][0-9]{3}" maxLength={4}
                value={draft.kpssYear} onChange={e=>change({kpssYear:e.target.value})}/></label>
              <label>KPSS puanı <small>0–100</small><input inputMode="decimal" maxLength={14}
                value={draft.kpssScore} onChange={e=>change({kpssScore:e.target.value})}/></label>
              {tags('languageExams','Dil sınavları','Sınav, dil, yıl ve sonuç')}
              {tags('qualificationCodes','Nitelik kodları','Her kodu ayrı ekle')}
            </div></section>
            <section><h2>Teknik beceriler</h2>{tags('skills','Beceriler','Örn. Java')}</section>
            <section><h2>Kariyer tercihleri</h2><div className="profile-fields">
              {tags('roles','Hedef roller','Örn. Yazılım geliştirici')}
              <div className="wide"><label>Tercih edilen şehirler <small>En fazla 10</small>
                <select value="" disabled={draft.cities.length >= 10} onChange={e => change({ cities: [...draft.cities,e.target.value] })}>
                  <option disabled value="">Şehir ekle</option>{cityOptions.map(([code,name]) =>
                    <option key={code} value={code} disabled={draft.cities.includes(code)}>{name}</option>)}</select></label>{chips('cities')}</div>
              {tags('industries','Sektörler','Örn. Teknoloji')}
              {choices('employmentTypes','İstihdam türü',employment)}
              {choices('workModes','Çalışma düzeni',modes)}
            </div></section>
          </fieldset>
          <footer className={dirty || message ? 'active' : undefined}><span role="status">{message || (dirty ? 'Kaydedilmemiş değişiklikler' : '')}</span>
            <button type="button" disabled={!dirty || status === 'saving'} onClick={() => {
              setDraft(initial); setInput(emptyInputs); setMessage('Değişiklikler geri alındı.')
            }}>Vazgeç</button>
            <button type="submit" disabled={!dirty || status === 'saving'}>{status === 'saving' ? 'Kaydediliyor…' : 'Kaydet'}</button>
          </footer>
        </form>}
    </main>
  </div>
}
