import { useState, type FormEvent } from 'react'
import { api, ApiError, type Admin } from './api'
import logo from './assets/logo.png'

export function LoginPage({ onLogin }: { onLogin: (admin: Admin) => void }) {
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [visible, setVisible] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function submit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      onLogin(await api<Admin>('login', 'POST', { email, password }))
    } catch (e) {
      setError((e as ApiError).message)
      setBusy(false)
    }
  }

  return (
    <main className="page">
      <form className="card" onSubmit={submit}>
        <div className="center">
          <h1><img className="logo" src={logo} alt="Primelife Club" /></h1>
          <p className="soft">Log in to manage the app</p>
        </div>

        <label>
          Email
          <input
            type="email" name="email" autoComplete="username" placeholder="you@email.com" required autoFocus
            value={email} onChange={(e) => setEmail(e.target.value)}
          />
        </label>

        <div>
          <label htmlFor="password">Password</label>
          <div className="row">
            <input
              id="password" type={visible ? 'text' : 'password'} name="password" autoComplete="current-password"
              placeholder="Your password" required value={password} onChange={(e) => setPassword(e.target.value)}
            />
            <button type="button" className="secondary" aria-label={visible ? 'Hide password' : 'Show password'} onClick={() => setVisible(!visible)}>
              {visible ? 'Hide' : 'Show'}
            </button>
          </div>
        </div>

        {error && <p role="alert" className="error">{error}</p>}
        <button disabled={busy}>{busy ? 'Please wait...' : 'Log in'}</button>
      </form>
    </main>
  )
}
