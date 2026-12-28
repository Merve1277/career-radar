import { SyncPanel } from './Notifications'
import { Bookmark, Bookmarks } from './Bookmark'
import { useEffect, useState } from 'react'
import { fetchOverview, type Overview, type RecentJob, type Source } from './dashboardApi'
import './dashboard.css'

import { Icon, Navigation, Timestamp, cityNames, modes, levels, sourceNames } from './AppShell'

function JobRow({ job }: { job: RecentJob }) {
  return <li className="job-row">
    <div>
      <h3><a className="job-link" href={'/jobs/' + job.id + '?from=dashboard'}>
        {job.title.replace(/^Demo — /, '')}<Icon name="arrow" /></a></h3>
      <p>{job.company}{job.isDemo && ' · ' + (job.cityCode ? cityNames[job.cityCode] ?? job.cityCode : 'Şehir belirtilmemiş')}</p>
      <p>{job.workMode ? modes[job.workMode] : 'Çalışma biçimi belirtilmemiş'}{job.level ? ' · ' + levels[job.level] : job.isDemo ? ' · Seviye belirtilmemiş' : ''}</p>
    </div>
    <Bookmark job={job} />
    <div className="attribution">
      <strong>{sourceNames[job.sourceCode] ?? job.sourceCode}</strong>
      <p>{job.isDemo ? 'Son görülme' : 'Durum kontrolü'} <Timestamp value={job.lastSeenAt} /></p>
    </div>
  </li>
}

function SourceRow({ source }: { source: Source }) {
  return <li className="source-row">
    <h3>{sourceNames[source.code] ?? source.name}</h3>
    <span data-available={source.available}>{source.available ? 'İzinli' : 'Kapalı'}</span>
    <p>{source.code === 'JOBICY' ? <>Yerel gerçek ilan kataloğu</> : !source.isDemo ? (source.status === 'PERMISSION_REQUIRED' ? 'Canlı erişim için izin gerekiyor.' : 'Canlı erişim kapalı.')
      : !source.available ? 'Katalog erişimi kapalı.' : source.lastSuccessAt ?
        <>Son aktarım <Timestamp value={source.lastSuccessAt} /></> : 'Henüz veri aktarılmadı.'}</p>
  </li>
}

export function DashboardContent({ data }: { data: Overview }) {
  return <>
    <div className="metrics"><dl>
      {data.liveEnabled ? <>
        <div><dt>Gerçek ilan</dt><dd>{data.realJobs}</dd></div>
        <div><dt>Demo ilanı</dt><dd>{data.demoJobs}</dd></div>
        <div><dt>Gerçek + demo</dt><dd>{data.openJobs}</dd></div>
      </> : <><div><dt>Demo ilanı</dt><dd>{data.openJobs}</dd></div>
      <div><dt>Demo stajı</dt><dd>{data.internships}</dd></div>
      <div><dt>Demo şehirleri</dt><dd>{data.cities}</dd></div></>}
      </dl><div className="scope-art" aria-hidden="true"><i /><i /></div>
    </div>
    {data.liveEnabled && <SyncPanel />}
    <div className="dashboard-columns">
      <section id="recent" tabIndex={-1}>
        <h2>Son ilanlar</h2>
        {data.recentJobs.length ? <Bookmarks jobs={data.recentJobs}><ul>{data.recentJobs.map(job => <JobRow job={job} key={job.id} />)}</ul></Bookmarks>
          : <p className="notice">{data.liveEnabled ? 'Henüz açık ilan yok.' : 'Henüz açık demo ilanı yok.'} Veri aktarıldıktan sonra panoyu yenileyin.</p>}
      </section>
      <section id="sources" tabIndex={-1}>
        <h2>Kaynaklar</h2>
        {data.sources.length ? <ul>{data.sources.map(source => <SourceRow source={source} key={source.code} />)}</ul>
          : <p className="notice">Kayıtlı kaynak yok.</p>}
      </section>
    </div>
  </>
}

export default function Dashboard() {
  const [state, setState] = useState<Overview | 'loading' | 'error'>('loading')
  const [revision, setRevision] = useState(0)
  useEffect(() => {
    document.title = 'Genel bakış · CareerRadar'
    const controller = new AbortController()
    const signal = AbortSignal.any([controller.signal, AbortSignal.timeout(10000)])
    fetchOverview(signal).then(data => {
      if (!controller.signal.aborted) setState(data)
    }).catch(() => { if (!controller.signal.aborted) setState('error') })
    return () => controller.abort()
  }, [revision])
  const ready = typeof state === 'object'
  useEffect(() => {
    if (ready && ['#recent', '#sources'].includes(location.hash)) {
      document.getElementById(location.hash.slice(1))?.scrollIntoView()
    }
  }, [ready])
  return <div className="dashboard">
    <a className="skip-link" href="#overview">İçeriğe geç</a>
    <Navigation current="dashboard" />
    <main id="overview" tabIndex={-1}>
      <div className="dashboard-heading">
        <h1>Genel bakış</h1>
        <button disabled={state === 'loading'} onClick={() => { setState('loading'); setRevision(v => v + 1) }}>
          <Icon name="refresh" />{state === 'error' ? 'Tekrar dene' : 'Yenile'}
        </button>
      </div>
      {ready && !state.liveEnabled && <p className="demo-note"><strong>Demo verileri</strong> İlanlar kurgusaldır. Başvuru yapılamaz.</p>}
      <div role="status" className={ready ? 'sr-only' : 'notice'}>
        {ready ? 'Pano güncellendi.' : state === 'loading' ? 'Pano yükleniyor…' : 'Pano yüklenemedi. Bağlantınızı kontrol edip tekrar deneyin.'}
      </div>
      {ready && <DashboardContent data={state} />}
    </main>
  </div>
}
