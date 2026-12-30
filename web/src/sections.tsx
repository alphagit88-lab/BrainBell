import { useState } from 'react'
import { api, dateTime } from './api'
import { ErrorText, Pages, Percent, Table } from './parts'
import { useAction, useApi, usePage } from './useApi'

type Question = { id: number; body: string; status: string; opens_at: string | null; closes_at: string | null; answers: number; correct: number }
export type Numbers = { users: number; new_users: number; players: number; answers: number; correct: number; questions: Question[] }
export type Page<T> = { total: number; pages: number; items: T[] }
type Answer = { id: number; user: string; email: string; question: string; answer: string; is_correct: boolean; created_at: string }
type User = { id: number; name: string; email: string; joined_at: string; blocked: boolean; answers: number; correct: number; points: number }

const query = (values: Record<string, string | number>) => new URLSearchParams(Object.entries(values).map(([k, v]) => [k, String(v)]))

/** `from` is the start of the chosen period, or '' for all time. */
export function Overview({ from }: { from: string }) {
  const { data, error } = useApi<Numbers>(`dashboard?${query({ from })}`)
  return (
    <>
      <ErrorText>{error}</ErrorText>
      {data && (
        <dl className="numbers">
          <div className="purple"><dt>Registered users</dt><dd>{data.users}</dd></div>
          {from && <div className="pink"><dt>New users</dt><dd>{data.new_users}</dd></div>}
          <div className="blue"><dt>Players</dt><dd>{data.players}</dd></div>
          <div className="yellow"><dt>Answers</dt><dd>{data.answers}</dd></div>
          <div className="green"><dt>Correct answers</dt><dd>{data.answers ? `${Math.round((data.correct / data.answers) * 100)}%` : '-'}</dd></div>
        </dl>
      )}
    </>
  )
}

export function Answers({ from }: { from: string }) {
  const [questionId, setQuestionId] = useState('')
  const [result, setResult] = useState('')
  const [page, setPage] = usePage(from)
  const questions = useApi<Numbers>('dashboard').data?.questions.filter((it) => it.status !== 'Draft') ?? []
  const { data, error } = useApi<Page<Answer>>(`answers?${query({ from, question_id: questionId, result, page })}`)

  return (
    <>
      <div className="filters">
        <label>
          Question
          <select value={questionId} onChange={(e) => { setQuestionId(e.target.value); setPage(1) }}>
            <option value="">All questions</option>
            {questions.map((it) => <option key={it.id} value={it.id}>{it.body}</option>)}
          </select>
        </label>
        <label>
          Result
          <select value={result} onChange={(e) => { setResult(e.target.value); setPage(1) }}>
            <option value="">All</option>
            <option value="correct">Correct</option>
            <option value="wrong">Wrong</option>
          </select>
        </label>
        {data && <span className="soft">{data.total} found</span>}
      </div>
      <ErrorText>{error}</ErrorText>
      {data && (
        <>
          <Table
            heads={['User', 'Question', 'Answer', 'Result', 'Time']}
            empty="No answers for these filters."
            rows={data.items.map((it) => (
              <tr key={it.id}>
                <td>{it.user}<br /><span className="soft">{it.email}</span></td>
                <td>{it.question}</td>
                <td>{it.answer}</td>
                <td><span className={`pill ${it.is_correct ? 'good' : 'bad'}`}>{it.is_correct ? '✓ Correct' : '✕ Wrong'}</span></td>
                <td>{dateTime(it.created_at)}</td>
              </tr>
            ))}
          />
          <Pages page={page} pages={data.pages} onPage={setPage} />
        </>
      )}
    </>
  )
}

export function Users({ from }: { from: string }) {
  const [search, setSearch] = useState('')
  const [page, setPage] = usePage(from)
  const { data, error, reload } = useApi<Page<User>>(`users?${query({ from, search, page })}`)
  const action = useAction(reload)

  return (
    <>
      <div className="filters">
        <label>
          Search
          <input type="search" placeholder="Name or email" maxLength={100} value={search} onChange={(e) => { setSearch(e.target.value); setPage(1) }} />
        </label>
        {data && <span className="soft">{data.total} found</span>}
      </div>
      <ErrorText>{action.error || error}</ErrorText>
      {data && (
        <>
          <Table
            heads={['User', 'Joined', 'Answers', 'Correct', 'Points', 'Actions']}
            empty="No users found."
            rows={data.items.map((it) => (
              <tr key={it.id}>
                <td>{it.name} {it.blocked && <span className="pill bad">Blocked</span>}<br /><span className="soft">{it.email}</span></td>
                <td>{dateTime(it.joined_at)}</td>
                <td>{it.answers}</td>
                <td><Percent part={it.correct} all={it.answers} /></td>
                <td>{it.points}</td>
                <td>
                  <button
                    className={`secondary ${it.blocked ? '' : 'danger'}`}
                    onClick={() => (it.blocked || confirm(`Block ${it.name}? They cannot use the app until you unblock them.`)) && action.run(() => api(`users/${it.id}/block`, 'PUT', { blocked: !it.blocked }))}
                  >
                    {it.blocked ? 'Unblock' : 'Block'}
                  </button>
                </td>
              </tr>
            ))}
          />
          <Pages page={page} pages={data.pages} onPage={setPage} />
        </>
      )}
    </>
  )
}
