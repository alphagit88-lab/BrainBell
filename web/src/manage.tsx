import { useState, type ReactNode } from 'react'
import { api, ApiError, dateTime } from './api'
import { Editor, ErrorText, Pages, Percent, Table } from './parts'
import type { Numbers, Page } from './sections'
import { useAction, useApi } from './useApi'

/** A date for <input type="datetime-local">, which works in the admin's own time zone. */
function localTime(value: string | null) {
  if (!value) return ''
  const date = new Date(value)
  return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 16)
}
const utcTime = (value: FormDataEntryValue | null) => (value ? new Date(String(value)).toISOString() : null)

type FullQuestion = { id: number; body: string; explanation: string | null; points: number; opens_at: string | null; closes_at: string | null; options: string[]; correct: number }

export function Questions({ from }: { from: string }) {
  const { data, error, reload } = useApi<Numbers>(`dashboard?${new URLSearchParams({ from })}`)
  const [editing, setEditing] = useState<FullQuestion | 'new'>()
  const action = useAction(reload)

  if (editing) {
    return <QuestionForm question={editing === 'new' ? undefined : editing} onClose={() => { setEditing(undefined); reload() }} />
  }
  return (
    <>
      <div><button onClick={() => setEditing('new')}>+ New question</button></div>
      <ErrorText>{action.error || error}</ErrorText>
      {data && (
        <Table
          heads={['Question', 'Status', 'Opens', 'Closes', 'Answers', 'Correct', 'Actions']}
          empty="No questions yet. Press “New question” to add the first one."
          rows={data.questions.map((it) => (
            <tr key={it.id}>
              <td>{it.body}</td>
              <td><span className={`pill ${it.status.toLowerCase()}`}>{it.status}</span></td>
              <td>{dateTime(it.opens_at)}</td>
              <td>{dateTime(it.closes_at)}</td>
              <td>{it.answers}</td>
              <td><Percent part={it.correct} all={it.answers} /></td>
              <td>
                {it.status === 'Open' && (
                  <button className="secondary" onClick={() => confirm(`Close this question now? Nobody can answer it after that.\n\n${it.body}`) && action.run(() => api(`questions/${it.id}/close`, 'POST'))}>Close now</button>
                )}
                {(it.status === 'Draft' || it.status === 'Scheduled') && (
                  <EditDelete
                    name={it.body}
                    onEdit={() => action.run(async () => setEditing(await api<FullQuestion>(`questions/${it.id}`)))}
                    onDelete={() => action.run(() => api(`questions/${it.id}`, 'DELETE'))}
                  />
                )}
              </td>
            </tr>
          ))}
        />
      )}
    </>
  )
}

function QuestionForm({ question, onClose }: { question?: FullQuestion; onClose: () => void }) {
  const [opensAt] = useState(() => localTime(question ? question.opens_at : new Date().toISOString()))
  return (
    <Editor
      title={question ? 'Edit question' : 'New question'}
      submits={publishOrDraft}
      onClose={onClose}
      onSave={(form, submit) => api(question ? `questions/${question.id}` : 'questions', question ? 'PUT' : 'POST', {
        body: form.get('body'),
        options: form.getAll('option'),
        correct: form.get('correct'),
        explanation: form.get('explanation'),
        points: form.get('points'),
        opens_at: utcTime(form.get('opens_at')),
        closes_at: utcTime(form.get('closes_at')),
        publish: submit === 'publish',
      })}
    >
      <label>Question<textarea name="body" required maxLength={500} rows={2} defaultValue={question?.body} autoFocus /></label>
      <fieldset>
        <legend>4 answers. Mark the correct one.</legend>
        {[0, 1, 2, 3].map((i) => (
          <div className="option" key={i}>
            <input type="radio" name="correct" value={i} required defaultChecked={question?.correct === i} aria-label={`Answer ${i + 1} is correct`} />
            <input name="option" required maxLength={255} placeholder={`Answer ${i + 1}`} aria-label={`Answer ${i + 1}`} defaultValue={question?.options[i]} />
          </div>
        ))}
      </fieldset>
      <label>Explanation, shown after answering (optional)<textarea name="explanation" maxLength={1000} rows={2} defaultValue={question?.explanation ?? ''} /></label>
      <div className="columns">
        <label>Opens<input type="datetime-local" name="opens_at" defaultValue={opensAt} /></label>
        <label>Closes<input type="datetime-local" name="closes_at" defaultValue={localTime(question?.closes_at ?? null)} /></label>
        <label>Points<input type="number" name="points" required min={1} max={1000} defaultValue={question?.points ?? 10} /></label>
      </div>
      <p className="soft">“Publish” shows the question in the app at the opening time. After it opens, it cannot be changed.</p>
    </Editor>
  )
}

function EditDelete({ name, onEdit, onDelete }: { name: string; onEdit: () => void; onDelete: () => void }) {
  return (
    <div className="row">
      <button className="secondary" onClick={onEdit}>Edit</button>
      <button className="secondary danger" onClick={() => confirm(`Delete this? You cannot undo it.\n\n${name}`) && onDelete()}>Delete</button>
    </div>
  )
}

/** A paged list with New, Edit and Delete, for content without rules about when it can change. */
const saveOnly = [{ value: 'save', label: 'Save' }]
const publishOrDraft = [{ value: 'publish', label: 'Publish' }, { value: 'draft', label: 'Save as draft' }]

function Crud<T extends { id: number }>({ path, one, heads, cells, nameOf, fields, toBody, submits = saveOnly }: {
  path: string
  one: string
  heads: string[]
  cells: (item: T) => ReactNode[]
  nameOf: (item: T) => string
  fields: (item?: T) => ReactNode
  toBody: (form: FormData, submit: string) => object
  submits?: { value: string; label: string }[]
}) {
  const [page, setPage] = useState(1)
  const [editing, setEditing] = useState<T | 'new'>()
  const { data, error, reload } = useApi<Page<T>>(`${path}?page=${page}`)
  const action = useAction(reload)

  if (editing) {
    const item = editing === 'new' ? undefined : editing
    return (
      <Editor
        title={item ? `Edit ${one}` : `New ${one}`}
        submits={submits}
        onClose={() => { setEditing(undefined); reload() }}
        onSave={(form, submit) => api(item ? `${path}/${item.id}` : path, item ? 'PUT' : 'POST', toBody(form, submit))}
      >
        {fields(item)}
      </Editor>
    )
  }
  return (
    <>
      <div><button onClick={() => setEditing('new')}>+ New {one}</button></div>
      <ErrorText>{action.error || error}</ErrorText>
      {data && (
        <>
          <Table
            heads={[...heads, 'Actions']}
            empty={page > 1 ? 'Nothing on this page.' : `Nothing yet. Press “New ${one}” to add the first one.`}
            rows={data.items.map((it) => (
              <tr key={it.id}>
                {cells(it).map((cell, i) => <td key={heads[i]}>{cell}</td>)}
                <td>
                  <EditDelete name={nameOf(it)} onEdit={() => setEditing(it)} onDelete={() => action.run(() => api(`${path}/${it.id}`, 'DELETE'))} />
                </td>
              </tr>
            ))}
          />
          <Pages page={page} pages={Math.max(page, data.pages)} onPage={setPage} />
        </>
      )}
    </>
  )
}

function Kind({ kinds, value }: { kinds: Record<string, string>; value?: string }) {
  return (
    <label>
      Type
      <select name="kind" defaultValue={value}>
        {Object.entries(kinds).map(([id, name]) => <option key={id} value={id}>{name}</option>)}
      </select>
    </label>
  )
}

type Event = { id: number; title: string; kind: string; starts_at: string; place: string; details: string | null; publish_at: string | null; status: string; interested: number }
const eventKinds: Record<string, string> = { show: 'Show', trip: 'Local trip', checkup: 'Health checkup', charity: 'Charity drive', tour: 'International tour' }

export function Events() {
  return (
    <Crud<Event>
      path="events" one="event" heads={['Event', 'Status', 'Type', 'When', 'Place', 'Interested']}
      submits={publishOrDraft}
      nameOf={(it) => it.title}
      cells={(it) => [
        it.title,
        <Status key="status" name={it.status} from={it.publish_at && dateTime(it.publish_at)} />,
        eventKinds[it.kind], dateTime(it.starts_at), it.place,
        <Interested key="interested" event={it} />,
      ]}
      toBody={(form, submit) => ({
        ...Object.fromEntries(form),
        starts_at: utcTime(form.get('starts_at')),
        publish_at: submit === 'draft' ? null : (utcTime(form.get('publish_at')) ?? new Date().toISOString()),
      })}
      fields={(it) => (
        <>
          <label>Name<input name="title" required maxLength={120} defaultValue={it?.title} autoFocus /></label>
          <div className="columns">
            <Kind kinds={eventKinds} value={it?.kind} />
            <label>Date and time<input type="datetime-local" name="starts_at" required defaultValue={localTime(it?.starts_at ?? null)} /></label>
          </div>
          <label>Place<input name="place" required maxLength={160} defaultValue={it?.place} /></label>
          <label>Details (optional)<textarea name="details" maxLength={2000} rows={4} defaultValue={it?.details ?? ''} /></label>
          <label>Show in the app from (empty = now)<input type="datetime-local" name="publish_at" defaultValue={localTime(it?.publish_at ?? null)} /></label>
        </>
      )}
    />
  )
}

function Status({ name, from }: { name: string; from: string | null }) {
  const colors: Record<string, string> = { 'In app': 'good', Today: 'good', Scheduled: 'scheduled', Draft: 'draft' }
  return (
    <>
      <span className={`pill ${colors[name] ?? 'closed'}`}>{name}</span>
      {name === 'Scheduled' && from && <><br /><span className="soft">from {from}</span></>}
    </>
  )
}

/** How many people are interested. Press it to see who. */
function Interested({ event }: { event: Event }) {
  const [people, setPeople] = useState<{ id: number; name: string; email: string }[]>()
  const { error, run } = useAction(() => {})
  if (error) return <ErrorText>{error}</ErrorText>
  if (people) return <ul className="people">{people.map((it) => <li key={it.id}>{it.name}<br /><span className="soft">{it.email}</span></li>)}</ul>
  if (!event.interested) return 0
  return <button className="secondary" onClick={() => run(async () => setPeople(await api(`events/${event.id}`)))}>{event.interested} · See who</button>
}

/** Where a day is, seen from the admin's own today. */
function dayStatus(day: string) {
  const today = localTime(new Date().toISOString()).slice(0, 10)
  return day === today ? 'Today' : day > today ? 'Scheduled' : 'Over'
}

type Puzzle = { id: number; kind: string; body: string; answer: string; show_on: string }
const puzzleKinds: Record<string, string> = { song: 'Song', word: 'Word game', memory: 'Memory game' }

export function Puzzles() {
  return (
    <Crud<Puzzle>
      path="puzzles" one="puzzle" heads={['Puzzle', 'Status', 'Type', 'Answer', 'Day']}
      nameOf={(it) => it.body}
      cells={(it) => [it.body, <Status key="status" name={dayStatus(it.show_on)} from={null} />, puzzleKinds[it.kind], it.answer, it.show_on]}
      toBody={(form) => Object.fromEntries(form)}
      fields={(it) => (
        <>
          <label>Puzzle<textarea name="body" required maxLength={1000} rows={3} defaultValue={it?.body} autoFocus /></label>
          <label>Answer<input name="answer" required maxLength={255} defaultValue={it?.answer} /></label>
          <div className="columns">
            <Kind kinds={puzzleKinds} value={it?.kind} />
            <label>Day to show it (up to 2 a day)<input type="date" name="show_on" required defaultValue={it?.show_on} /></label>
          </div>
        </>
      )}
    />
  )
}

type MoodMessage = { id: number; mood: string; body: string; show_on: string | null }
const moods: Record<string, string> = { good: '😊 Good', okay: '😐 Okay', low: '😔 Low' }

export function Moods() {
  return (
    <Crud<MoodMessage>
      path="mood-messages" one="message" heads={['Message', 'Mood', 'Day']}
      nameOf={(it) => it.body}
      cells={(it) => [it.body, moods[it.mood], it.show_on ?? 'Every day']}
      toBody={(form) => ({ ...Object.fromEntries(form), show_on: form.get('show_on') || null })}
      fields={(it) => (
        <>
          <label>
            When someone feels
            <select name="mood" defaultValue={it?.mood}>
              {Object.entries(moods).map(([id, name]) => <option key={id} value={id}>{name}</option>)}
            </select>
          </label>
          <label>The app says<textarea name="body" required maxLength={300} rows={3} defaultValue={it?.body} /></label>
          <label>Only on this day (empty = every day)<input type="date" name="show_on" defaultValue={it?.show_on ?? ''} /></label>
        </>
      )}
    />
  )
}

type Version = { latest: string; minimum: string; message: string | null }

export function AppVersion() {
  const { data, error, reload } = useApi<Version>('app-version')
  const [editing, setEditing] = useState(false)

  async function save(form: FormData) {
    const body = { ...Object.fromEntries(form), message: form.get('message') || null } as Version
    if (body.minimum !== data?.minimum && !confirm(`People with a version older than ${body.minimum} cannot use the app until they update. Is version ${body.latest} already in the Play Store?`)) {
      throw new ApiError(0, 'Not saved.')
    }
    await api('app-version', 'PUT', body)
  }

  if (editing && data) {
    const version = { required: true, maxLength: 14, inputMode: 'decimal' as const, placeholder: '1.2' }
    return (
      <Editor title="Change app version" submits={[{ value: 'save', label: 'Save' }]} onSave={save} onClose={() => { setEditing(false); reload() }}>
        <p className="soft">First put the new version in the Play Store. Then change the numbers here.</p>
        <div className="columns">
          <label>Newest version<input name="latest" {...version} defaultValue={data.latest} autoFocus /></label>
          <label>Oldest version still allowed<input name="minimum" {...version} defaultValue={data.minimum} /></label>
        </div>
        <label>Message (optional)<textarea name="message" maxLength={200} rows={2} placeholder="New puzzles added!" defaultValue={data.message ?? ''} /></label>
      </Editor>
    )
  }
  return (
    <>
      <div><button disabled={!data} onClick={() => setEditing(true)}>Change</button></div>
      <ErrorText>{error}</ErrorText>
      {data && (
        <Table
          heads={['Who', 'What they see']} empty=""
          rows={[
            <tr key="new"><td>Version {data.latest} or newer</td><td>Nothing, the app opens as normal</td></tr>,
            data.latest !== data.minimum && <tr key="old"><td>From {data.minimum}, but older than {data.latest}</td><td>"Update available", with Update and Later</td></tr>,
            <tr key="stop"><td>Older than {data.minimum}</td><td>"Please update", they cannot use the app until they do</td></tr>,
            <tr key="text"><td>Message</td><td>{data.message ?? '-'}</td></tr>,
          ]}
        />
      )}
    </>
  )
}
