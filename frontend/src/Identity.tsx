import { useEffect, useState } from 'react'
import { Icon, Navigation } from './AppShell'
import { ExpiredSession, logout, type Session } from './identityApi'
import { useIdentity, type State } from './useIdentity'
import './identity.css'

export function LoginAction({ session }: { session: Session }) {
  if (session.authenticated) return <a className="identity-action" href="/account">Hesabıma git <Icon name="arrow" /></a>
  if (!session.loginAvailable) return <p role="status">Bu ortamda giriş etkin değil. İlanları oturum açmadan inceleyebilirsin.</p>
  return <a className="identity-action" href="/api/v1/auth/login">Giriş yap <Icon name="arrow" /></a>
}

function Feedback({ state, retry }: { state: State, retry: () => void }) {
  if (state === 'loading') return <p role="status">Oturum kontrol ediliyor…</p>
  if (state === 'expired') return <div role="status"><p>Oturumun sona erdi veya henüz giriş yapmadın.</p>
    <a className="identity-action" href="/login">Giriş yap <Icon name="arrow" /></a></div>
  return <div role="alert"><p>Oturum bilgisine ulaşılamadı.</p>
    <button className="identity-action" onClick={retry}>Tekrar dene</button></div>
}

export function Login() {
  const { state, reload } = useIdentity(false)
  const params = new URLSearchParams(location.search)
  useEffect(() => { document.title = 'Giriş yap · CareerRadar' }, [])
  return <div className="identity-page">
    <a className="skip-link" href="#login">İçeriğe geç</a>
    <header>
      <a className="wordmark" href="/"><span className="brand-symbol" aria-hidden="true"><span /></span>
        CareerRadar<span className="brand-period">.</span></a>
      <a className="public-link" href="/jobs">İlanları keşfet <Icon name="arrow" /></a>
    </header>
    <main id="login" tabIndex={-1}>
      <div className="login-copy">
        <h1>Hesabına<br /><em>giriş yap.</em></h1>
        {typeof state === 'object' && state.session.loginAvailable && !state.session.authenticated &&
          <p>Güvenli giriş sayfasına yönlendirileceksin. Parolan CareerRadar ile paylaşılmaz.</p>}
        {params.has('error') && <p className="identity-error" role="alert">Giriş tamamlanamadı. Yeniden deneyebilirsin.</p>}
        {params.has('signedOut') && typeof state === 'object' && !state.session.authenticated && <p role="status">CareerRadar oturumun kapatıldı.</p>}
        {typeof state === 'object' ? <LoginAction session={state.session} /> : <Feedback state={state} retry={reload} />}
        <a className="public-link" href="/dashboard"><Icon name="back" />Oturum açmadan panoya dön</a>
      </div>
      <div className="login-art" aria-hidden="true">
        <svg viewBox="0 0 520 560" preserveAspectRatio="xMidYMid slice">
          <g transform="translate(272 300)">
            <circle r="225" fill="#28233d" />
            <path d="M0 0 L-78 -211 A225 225 0 0 1 178 -138Z" fill="#ff795d"/>
            <g fill="none" stroke="#f8f5ed" opacity=".68">
              {[54,108,162,216].map(radius => <circle key={radius} r={radius} />)}
              <path d="M-225 0H225 M0 -225V225" />
            </g>
            <ellipse rx="292" ry="92" fill="none" stroke="#8064de" strokeWidth="3" transform="rotate(-34)" />
            <circle cx="-136" cy="60" r="12" fill="#dcef91" />
            <circle cx="142" cy="-92" r="8" fill="#fffefa" />
            <circle cx="20" cy="-155" r="14" fill="#28233d" />
            <circle r="51" fill="#eee9fc" />
            <g stroke="#28233d" strokeWidth="6" fill="none">
              <circle cy="-10" r="11" />
              <path d="M-22 23a22 19 0 0 1 44 0" strokeLinecap="round" />
            </g>
          </g>
        </svg>
      </div>
    </main>
  </div>
}

export function AccountPage() {
  const { state, reload } = useIdentity(true)
  const [busy, setBusy] = useState(false)
  const [failed, setFailed] = useState(false)
  useEffect(() => { document.title = 'Hesabım · CareerRadar' }, [])
  async function signOut(session: Session) {
    setBusy(true)
    setFailed(false)
    try {
      await logout(session.csrfToken)
      location.replace('/login?signedOut')
    } catch (error) {
      if (error instanceof ExpiredSession) reload()
      else setFailed(true)
      setBusy(false)
    }
  }
  return <div className="dashboard">
    <a className="skip-link" href="#account">İçeriğe geç</a>
    <Navigation current="account" />
    <main id="account" className="account" tabIndex={-1}>
      <h1>Hesabım</h1>
      {typeof state === 'object' && state.account ? <>
        <a className="identity-action" href="/profile">Kariyer profilim <Icon name="arrow" /></a>
        <section><h2>Oturum açık</h2>
          <p>Hesap oluşturma tarihi <time dateTime={state.account.createdAt}>{new Date(state.account.createdAt)
            .toLocaleDateString('tr-TR', { dateStyle: 'long', timeZone: 'Europe/Istanbul' })}</time></p>
        </section>
        <p>Çıkış yaptığında bu tarayıcıdaki CareerRadar oturumu kapanır. Giriş sağlayıcındaki oturum açık kalabilir.</p>
        <button disabled={busy} onClick={() => void signOut(state.session)}>{busy ? 'Çıkış yapılıyor…' : 'Çıkış yap'}</button>
        {failed && <p role="alert">Çıkış doğrulanamadı. Bağlantını kontrol edip tekrar dene.</p>}
      </> : <Feedback state={state} retry={reload} />}
    </main>
  </div>
}
