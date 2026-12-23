import { categories, type Recruitment } from './applicationsApi'

export function RecruitmentFields({ value:r, change }: { value:Recruitment, change:(patch:Recruitment)=>void }) {
  function text(key: keyof Recruitment, label:string, max:number, type='text') {
    const props = { value:String(r[key] ?? ''), maxLength:max,
      onChange:(e:React.ChangeEvent<HTMLInputElement|HTMLTextAreaElement>) => change({[key]:e.target.value}) }
    return <label className={max>300?'full':''}>{label}
      {type==='textarea' ? <textarea rows={2} {...props}/> : <input type={type} {...props}/>}</label>
  }
  function number(key:keyof Recruitment,label:string,min:number,max:number) {
    return <label>{label}<input type="number" min={min} max={max} step={key==='minimumScore'?'any':1}
      value={String(r[key] ?? '')} onChange={e=>change({[key]:e.target.value===''?null:e.target.valueAsNumber})}/></label>
  }
  return <>
    <label>Alım kategorisi<select value={r.category ?? ''} onChange={e=>change({category:e.target.value as Recruitment['category'] || null})}>
      <option value="">Belirtilmedi</option>{Object.entries(categories).map(([key,name])=>
        <option value={key} key={key}>{name}</option>)}</select></label>
    {number('quota','Kontenjan',1,1000000)}
    {text('employmentType','İstihdam türü',100)}
    {text('recruitmentType','Alım yöntemi',120)}
    {text('applicationUrl','Başvuru bağlantısı (doğrulanmadı)',2048,'url')}
    <details className="full requirements"><summary>KPSS, eğitim ve belgeler</summary>
      <div className="requirements-grid">
        {text('kpssType','KPSS puan türü',32)}
        {number('kpssYear','KPSS yılı',2000,9999)}
        {number('minimumScore','Taban puan',0,100)}
        {text('education','Eğitim düzeyi',250)}
        {text('degrees','Kabul edilen bölümler',1000,'textarea')}
        {text('codes','Nitelik kodları',500)}
        {text('requirements','Ek koşullar',2000,'textarea')}
        {text('documents','Gerekli belgeler',2000,'textarea')}
      </div>
    </details>
    <strong className="full">Takvim · Türkiye saati</strong>
    {text('opensOn','Başvuru açılışı',10,'date')}
    {text('examOn','Sınav tarihi',10,'date')}
  </>
}

export function ReminderFields({ value, change }: { value:Recruitment, change:(patch:Recruitment)=>void }) {
  return <div className="full reminder-options" role="group" aria-label="Uygulama içi hatırlatmalar">
    <strong>Son başvuru, sınav ve görüşmeyi hatırlat</strong>
    {([['remindWeek',7],['remindThree',3],['remindOne',1]] as const).map(([key,n])=>
      <label key={key} className="demo-choice"><input type="checkbox" checked={!!value[key]}
        onChange={e=>change({[key]:e.target.checked})}/>{n} gün önce</label>)}
  </div>
}
