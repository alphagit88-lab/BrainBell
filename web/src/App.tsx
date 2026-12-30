import { useCallback, useEffect, useState } from 'react'
import { api, ApiError, type Admin } from './api'
import { LoginPage } from './LoginPage'

export default function App() {
  const [admin, setAdmin] = useState<Admin | null>()
  const [error, setError] = useState('')

  const load = useCallback(() => {
    api<Admin>('me')
      .then(setAdmin)
      .catch((e: ApiError) => (e.status === 401 || e.status === 403 ? setAdmin(null) : setError(e.message)))
  }, [])
  useEffect(load, [load])

  if (error) {
    return (
      <main className="page">
        <div className="card">
          <p role="alert" className="error">{error}</p>
          <button className="secondary" onClick={() => { setError(''); load() }}>Try again</button>
        </div>
      </main>
    )
  }
  if (admin === undefined) return null // asking the server who is logged in
  if (admin === null) return <LoginPage onLogin={setAdmin} />

  const logOut = () =>
    api('logout', 'POST')
      .then(() => setAdmin(null))
      .catch((e: ApiError) => (e.status === 401 ? setAdmin(null) : setError(e.message)))

  return (
    <main className="page">
      <div className="card">
        <h1>Hello, {admin.name}!</h1>
        <p className="soft">You are logged in. Questions come here next.</p>
        <button className="secondary" onClick={logOut}>Log out</button>
      </div>
    </main>
  )
}
