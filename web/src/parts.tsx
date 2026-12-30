import { useState, type FormEvent, type ReactNode } from 'react'
import type { ApiError } from './api'

export function Percent({ part, all }: { part: number; all: number }) {
  if (!all) return <span className="soft">No answers</span>
  const value = Math.round((part / all) * 100)
  return (
    <span className="percent">
      <span className="bar" aria-hidden="true"><span style={{ width: `${value}%` }} /></span>
      {value}%
    </span>
  )
}

export function ErrorText({ children }: { children: string }) {
  return children && <p role="alert" className="error">{children}</p>
}

/** `empty` shows when there are no rows. */
export function Table({ heads, rows, empty }: { heads: string[]; rows: ReactNode[]; empty: string }) {
  return (
    <div className="table">
      <table>
        <thead><tr>{heads.map((it) => <th key={it}>{it}</th>)}</tr></thead>
        <tbody>{rows.length ? rows : <tr><td colSpan={heads.length}>{empty}</td></tr>}</tbody>
      </table>
    </div>
  )
}

export function Pages({ page, pages, onPage }: { page: number; pages: number; onPage: (page: number) => void }) {
  if (pages <= 1) return null
  return (
    <div className="filters">
      <button className="secondary" disabled={page === 1} onClick={() => onPage(page - 1)}>Previous</button>
      <span>Page {page} of {pages}</span>
      <button className="secondary" disabled={page >= pages} onClick={() => onPage(page + 1)}>Next</button>
    </div>
  )
}

/** A form that stays open, with everything typed, when saving fails. The first submit button is the main one. */
export function Editor({ title, submits, children, onSave, onClose }: {
  title: string
  submits: { value: string; label: string }[]
  children: ReactNode
  onSave: (form: FormData, submit: string) => Promise<unknown>
  onClose: () => void
}) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const button = (event.nativeEvent as SubmitEvent).submitter as HTMLButtonElement
    setBusy(true)
    setError('')
    try {
      await onSave(new FormData(event.currentTarget), button.value)
      onClose()
    } catch (e) {
      setError((e as ApiError).message)
      setBusy(false)
    }
  }

  return (
    <form className="card editor" onSubmit={submit}>
      <h2>{title}</h2>
      {children}
      <ErrorText>{error}</ErrorText>
      <div className="filters">
        {submits.map((it, i) => <button key={it.value} value={it.value} className={i ? 'secondary' : ''} disabled={busy}>{it.label}</button>)}
        <button type="button" className="secondary" onClick={onClose}>Cancel</button>
      </div>
    </form>
  )
}
