import { useEffect, useRef, useState } from 'react'
import { checkBackend, type ConnectionStatus } from './health'

const statusCopy = {
  checking: { title: 'Bağlantı kontrol ediliyor', detail: 'Sunucudan yanıt bekleniyor.' },
  ready: { title: 'Sistem hazır', detail: 'Backend ve veritabanı bağlantısı çalışıyor.' },
  unavailable: { title: 'Bağlantı kurulamadı', detail: 'Backend veya veritabanı hazır değil. Biraz sonra tekrar deneyin.' },
} satisfies Record<ConnectionStatus, { title: string; detail: string }>

export default function App() {
  const [status, setStatus] = useState<ConnectionStatus>('checking')
  const [checkedAt, setCheckedAt] = useState<Date | null>(null)
  const active = useRef<AbortController | null>(null)

  async function refresh() {
    active.current?.abort()
    const controller = new AbortController()
    active.current = controller
    setStatus('checking')
    const timeout = window.setTimeout(() => controller.abort(), 6000)
    try {
      const nextStatus = await checkBackend(controller.signal)
      if (active.current === controller) {
        setStatus(nextStatus)
        setCheckedAt(new Date())
      }
    } finally {
      window.clearTimeout(timeout)
    }
  }

  useEffect(() => {
    void refresh()
    return () => {
      active.current?.abort()
      active.current = null
    }
  }, [])

  return (
    <div className="page">
      <a className="skip-link" href="#main">İçeriğe geç</a>
      <header className="shell masthead">
        <div className="wordmark">
          <span className="brand-symbol" aria-hidden="true"><span /></span>
          CareerRadar<span className="brand-period">.</span>
        </div>
        <span className="edition">Geliştirme ortamı <span aria-hidden="true">/</span> M1</span>
      </header>
      <main id="main" className="shell main-content" data-enter>
        <section className="hero" aria-labelledby="title">
          <div className="hero-copy">
            <p className="eyebrow"><span aria-hidden="true" /> Kariyer keşfi</p>
            <h1 id="title">Bir sonraki<br className="desktop-break" /> adımın <em>radarında.</em></h1>
            <p className="intro">Türkiye’de teknoloji kariyerine adım atanlar için yeni bir keşif alanı. CareerRadar geliştiriliyor.</p>
          </div>
          <div className="radar-art" role="img" aria-label="Lavanta zemin üzerinde mercan renkli tarama alanı ve lime renkli sinyallerden oluşan soyut radar illüstrasyonu">
            <div className="art-axis art-axis-x" aria-hidden="true" />
            <div className="art-axis art-axis-y" aria-hidden="true" />
            <div className="radar-disc" aria-hidden="true">
              <span className="radar-ring ring-outer" />
              <span className="radar-ring ring-middle" />
              <span className="radar-ring ring-inner" />
              <span className="radar-sweep" />
              <span className="radar-cross cross-horizontal" />
              <span className="radar-cross cross-vertical" />
              <span className="radar-center" />
              <span className="radar-signal signal-one" />
              <span className="radar-signal signal-two" />
              <span className="radar-signal signal-three" />
            </div>
            <span className="art-orbit" aria-hidden="true" />
            <span className="art-corner" aria-hidden="true">✳</span>
            <span className="art-index" aria-hidden="true">N<span>↑</span></span>
          </div>
        </section>
        <section className={`connection-band ${status}`} aria-labelledby="connection-title">
          <div className="connection-label">
            <span className={`connection-dot ${status}`} aria-hidden="true" />
            <p id="connection-title">Sistem bağlantısı</p>
          </div>
          <div className="connection-message" role="status" aria-live="polite">
            <h2>{statusCopy[status].title}</h2>
            <p>{statusCopy[status].detail}</p>
          </div>
          <div className="connection-action">
            <button type="button" onClick={() => void refresh()} disabled={status === 'checking'} className="refresh-button">
              Tekrar kontrol et <span aria-hidden="true">↻</span>
            </button>
            {checkedAt && <time dateTime={checkedAt.toISOString()}>Son kontrol {checkedAt.toLocaleTimeString('tr-TR')}</time>}
          </div>
        </section>
      </main>
      <footer className="shell colophon">
        <span>CareerRadar</span>
        <span>Proje temeli · M1</span>
      </footer>
    </div>
  )
}
