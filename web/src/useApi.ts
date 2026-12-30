import { useEffect, useState } from 'react'
import { api, ApiError } from './api'

/** Loads `path` again whenever it changes. The old data stays on screen until the new data arrives. */
export function useApi<T>(path: string) {
  const [data, setData] = useState<T>()
  const [error, setError] = useState('')
  const [version, setVersion] = useState(0)

  useEffect(() => {
    let old = false // a slow reply for an earlier filter must not replace a newer one
    api<T>(path)
      .then((it) => { if (!old) { setData(it); setError('') } })
      .catch((e: ApiError) => {
        if (old) return
        if (e.status === 401 || e.status === 403) location.reload() // logged out: this opens the login page
        else setError(e.message)
      })
    return () => { old = true }
  }, [path, version])

  return { data, error, reload: () => setVersion((it) => it + 1) }
}

/** Runs a change such as delete, then loads the list again. */
export function useAction(reload: () => void) {
  const [error, setError] = useState('')
  async function run(change: () => Promise<unknown>) {
    setError('')
    try {
      await change()
    } catch (e) {
      setError((e as ApiError).message)
    }
    reload() // also after an error: the list on screen may be old
  }
  return { error, run }
}

/** The page number of a list. It goes back to 1 when `from` (the period) changes. */
export function usePage(from: string) {
  const [state, setState] = useState({ from, page: 1 })
  return [state.from === from ? state.page : 1, (page: number) => setState({ from, page })] as const
}
