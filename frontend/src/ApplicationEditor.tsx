import { RecruitmentFields, ReminderFields } from './RecruitmentFields'
import type { Recruitment } from './applicationsApi'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Timestamp } from './AppShell'
import { applicationRequest, labels, statuses, today, type Change, type Draft, type Status } from './applicationsApi'
import { ExpiredSession } from './identityApi'

export type Editor = { draft: Draft, id?: string, version?: number, history: Change[] }

export function StatusOptions() {
  return statuses.map(status => <option key={status} value={status}>{labels[status]}</option>)
}

export function ApplicationEditor({ editor, csrf, close, expired }: {
  editor: Editor, csrf: string, close: (message?: string) => void, expired: () => void
}) {
  const dialog = useRef<HTMLDialogElement>(null)
  const [draft, setDraft] = useState<Draft>(editor.draft)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const dirty = draft !== editor.draft
  useEffect(() => {
    const el = dialog.current!
    el.showModal()
    return () => el.close()
  }, [])
  useEffect(() => {
    function warn(event: BeforeUnloadEvent) { event.preventDefault(); event.returnValue = true }
    if (dirty) window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [dirty])
  function cancel() {
    if (!busy && (!dirty || confirm('Kaydedilmemiş değişikliklerden vazgeçilsin mi?'))) close()
  }
  function change(patch: Partial<Draft>) { setDraft({ ...draft, ...patch }); setError('') }
  const recruitment = draft.recruitment ?? {}
  function patch(fields: Recruitment) { change({recruitment:{...recruitment,...fields}}) }
  async function submit(event: FormEvent) {
    event.preventDefault()
    if (busy) return
    if (!draft.company.trim() || !draft.position.trim()) return setError('Kurum ve pozisyon gerekli.')
    if (draft.appliedOn && draft.interviewOn && draft.interviewOn < draft.appliedOn)
      return setError('Görüşme tarihi başvuru tarihinden önce olamaz.')
    if (recruitment.deadlineTime && !draft.deadline) return setError('Saat için son başvuru gününü de gir.')
    if (recruitment.opensOn && [draft.deadline,draft.appliedOn].some(day=>day && day<recruitment.opensOn!))
      return setError('Başvuru ve son gün açılıştan önce olamaz.')
    for (const link of [draft.officialUrl, recruitment.applicationUrl]) if (link) {
      try {
        const url = new URL(link)
        if (url.protocol !== 'https:' || url.username || url.password || !url.hostname.includes('.')) throw Error()
      } catch { return setError('Kullanıcı bilgisi içermeyen bir HTTPS bağlantısı gir.') }
    }
    await write(false)
  }
  async function write(remove: boolean) {
    if (remove && !confirm('Bu kayıt ve durum geçmişi kalıcı olarak silinsin mi?')) return
    setBusy(true)
    setError('')
    const path = editor.id ? '/' + editor.id : ''
    try {
      if (remove) await applicationRequest(path + '?version=' + editor.version, { method: 'DELETE', csrf })
      else await applicationRequest(path, { method: editor.id ? 'PUT' : 'POST', csrf,
        body: { ...draft, version: editor.version } })
      close(remove ? 'Takip kaydı silindi.' : 'Takip kaydı kaydedildi.')
    } catch (cause) {
      if (cause instanceof ExpiredSession) expired()
      else setError(cause instanceof TypeError || cause instanceof DOMException
        ? 'İşlem doğrulanamadı. Bağlantını kontrol et.' : (cause as Error).message)
      setBusy(false)
    }
  }
  return <dialog ref={dialog} className="app-editor" aria-labelledby="editor-title"
    onCancel={e => { e.preventDefault(); cancel() }}>
    <form onSubmit={submit}>
      <header><h2 id="editor-title">{editor.id ? 'Kaydı düzenle' : 'Yeni takip kaydı'}</h2>
        <button type="button" aria-label="Kapat" disabled={busy} onClick={cancel}>×</button></header>
      <p>{draft.demo && 'Demo kaydı. '}Bu form yalnızca kişisel takip içindir. Başvuru göndermez. Bilmediğin alanları boş bırak.</p>
      <fieldset disabled={busy}>
        <label>Şirket veya kurum<input required maxLength={160} value={draft.company}
          onChange={e => change({ company: e.target.value })} /></label>
        <label>Pozisyon<input required maxLength={200} value={draft.position}
          onChange={e => change({ position: e.target.value })} /></label>
        <label>Şehir<input maxLength={80} value={draft.city ?? ''} onChange={e => change({city:e.target.value})} /></label>
        <label>Durum<select value={draft.status} onChange={e => change({status:e.target.value as Status})}><StatusOptions /></select></label>
        <label className="full">Resmî duyuru bağlantısı (doğrulanmadı)<input type="url" placeholder="https://" maxLength={2048}
          value={draft.officialUrl ?? ''} onChange={e => change({ officialUrl:e.target.value })} /></label>
        <RecruitmentFields value={recruitment} change={patch}/>
        <div className="date-fields full">
          <label>Son başvuru<input type="date" value={draft.deadline ?? ''} onChange={e => change({ deadline:e.target.value })} /></label>
          <label>Son başvuru saati<input type="time" value={recruitment.deadlineTime ?? ''}
            onChange={e=>patch({deadlineTime:e.target.value})}/></label>
          <label>Başvuru tarihi<input type="date" max={today()} value={draft.appliedOn ?? ''} onChange={e => change({ appliedOn:e.target.value })} /></label>
          <label>Görüşme tarihi<input type="date" value={draft.interviewOn ?? ''} onChange={e => change({ interviewOn:e.target.value })} /></label>
        </div>
        <ReminderFields value={recruitment} change={patch}/>
        <label className="full">Özel notlar<textarea rows={3} maxLength={3000} value={draft.notes ?? ''}
          onChange={e => change({ notes:e.target.value })} /></label>
        {!editor.id && !draft.jobId && <label className="full demo-choice"><input type="checkbox" checked={draft.demo}
          onChange={e => change({ demo:e.target.checked })} /> Demo kaydı olarak işaretle</label>}
      </fieldset>
      {editor.history.length > 0 && <details><summary>Durum geçmişi ({editor.history.length})</summary>
        <ol>{editor.history.map((item,i) => <li key={i}>{labels[item.status]} <Timestamp value={item.changedAt} /></li>)}</ol>
      </details>}
      {error && <p role="alert">{error}</p>}
      <footer>
        {editor.id && <button type="button" className="delete" disabled={busy} onClick={() => void write(true)}>Sil</button>}
        <button type="button" disabled={busy} onClick={cancel}>Vazgeç</button>
        <button className="primary" disabled={busy}>{busy ? 'Bekleniyor…' : 'Kaydet'}</button>
      </footer>
    </form>
  </dialog>
}
