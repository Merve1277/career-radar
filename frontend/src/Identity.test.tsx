import { renderToStaticMarkup } from 'react-dom/server'
import { afterEach, expect, it, vi } from 'vitest'
import { LoginAction } from './Identity'
import { ExpiredSession, logout, readAccount, readSession } from './identityApi'

afterEach(() => vi.unstubAllGlobals())

const session = {
  authenticated: false, loginAvailable: true, csrfToken: crypto.randomUUID(), timeoutSeconds: 1800,
}

it('links to the real authorization endpoint without collecting credentials', () => {
  const html = renderToStaticMarkup(<LoginAction session={session} />)
  expect(html).toContain('href="/api/v1/auth/login"')
  expect(html).not.toContain('<input')
  expect(html).not.toContain(session.csrfToken)
})

it('offers the account only when signed in and explains an unavailable provider', () => {
  const signedIn = renderToStaticMarkup(<LoginAction session={{ ...session, authenticated: true }} />)
  expect(signedIn).toContain('href="/account"')
  const disabled = renderToStaticMarkup(<LoginAction session={{ ...session, loginAvailable: false }} />)
  expect(disabled).not.toContain('href=')
  expect(disabled).toContain('giriş etkin değil')
})

it('reads uncached session state, then posts logout with the current CSRF token', async () => {
  const fetch = vi.fn().mockResolvedValueOnce(Response.json(session))
    .mockResolvedValueOnce(new Response(null, { status: 204 }))
  vi.stubGlobal('fetch', fetch)
  const data = await readSession(new AbortController().signal)
  await logout(data.csrfToken)
  expect(fetch).toHaveBeenNthCalledWith(1, '/api/v1/session', expect.objectContaining({
    credentials: 'same-origin', cache: 'no-store', redirect: 'error',
  }))
  expect(fetch).toHaveBeenNthCalledWith(2, '/api/v1/auth/logout', expect.objectContaining({
    method: 'POST', headers: { 'X-CSRF-TOKEN': session.csrfToken },
  }))
})

it('handles expired sessions and rejected logout without pretending success', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValueOnce(new Response(null, { status: 401 }))
    .mockResolvedValueOnce(new Response(null, { status: 403 }))
    .mockResolvedValueOnce(new Response(null, { status: 503 })))
  await expect(readAccount(new AbortController().signal)).rejects.toBeInstanceOf(ExpiredSession)
  await expect(logout(session.csrfToken)).rejects.toBeInstanceOf(ExpiredSession)
  await expect(logout(session.csrfToken)).rejects.toThrow('Logout failed')
})

it('rejects incomplete session or account metadata', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValueOnce(Response.json({ authenticated: true }))
    .mockResolvedValueOnce(Response.json({ createdAt: 'invalid' })))
  const signal = new AbortController().signal
  await expect(readSession(signal)).rejects.toThrow('Invalid session')
  await expect(readAccount(signal)).rejects.toThrow('Invalid account')
})
