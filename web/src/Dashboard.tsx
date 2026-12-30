import { useEffect, useState } from 'react'
import type { Admin } from './api'
import { AppVersion, Events, Moods, Puzzles, Questions } from './manage'
import { Answers, Overview, Users } from './sections'

const sections = [
  { id: 'overview', name: 'Overview', about: 'How the app is doing', Section: Overview, icon: 'M4 13h6V4H4zM14 20h6v-9h-6zM4 20h6v-3H4zM14 7h6V4h-6z' },
  { id: 'questions', name: 'Questions', about: 'Add questions and see how people did', Section: Questions, icon: 'M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18zM9.5 9.5a2.5 2.5 0 1 1 3.5 2.3c-.7.3-1 .8-1 1.7M12 16.8v.2' },
  { id: 'events', name: 'Events', about: 'Shows, trips, checkups, charity drives and tours', period: false, Section: Events, icon: 'M4 6h16v14H4zM4 10.5h16M8.5 3.5v4M15.5 3.5v4' },
  { id: 'puzzles', name: 'Puzzles', about: 'Daily Brain Spark: 1 or 2 short puzzles a day', period: false, Section: Puzzles, icon: 'M9.5 18h5M10.5 21h3M12 3a6 6 0 0 0-3.5 10.9c.6.5 1 1.200 1 2h5c0-.8.4-1.500 1-2A6 6 0 0 0 12 3z' },
  { id: 'mood', name: 'Mood', about: 'The kind words people see after their daily mood check-in', period: false, Section: Moods, icon: 'M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18zM8.5 14c1.800 2.400 5.200 2.400 7 0M9 9.500v.2M15 9.500v.2' },
  { id: 'answers', name: 'Answers', about: 'Who answered what', Section: Answers, icon: 'M4 5h16v11H10l-4 4v-4H4zM8.5 10.5l2.5 2.3l4.5-4.6' },
  { id: 'users', name: 'Users', about: 'Everyone who registered', Section: Users, icon: 'M12 4a4 4 0 1 0 0 8a4 4 0 0 0 0-8zM4.5 20c.8-3.6 3.6-5 7.5-5s6.7 1.4 7.5 5' },
  { id: 'version', name: 'App version', about: 'Ask people to update the app on their phone', period: false, Section: AppVersion, icon: 'M7 3h10v18H7zM12 7.5v7M9.300 12l2.700 2.700l2.700-2.700M11 18h2' },
]

/** Midnight, `days` - 1 days ago, in the admin's own time zone. */
function startOf(days: string) {
  if (!days) return ''
  const day = new Date()
  day.setHours(0, 0, 0, 0)
  day.setDate(day.getDate() - Number(days) + 1)
  return day.toISOString()
}

export function Dashboard({ admin, onLogOut }: { admin: Admin; onLogOut: () => void }) {
  const [days, setDays] = useState('')
  const [hash, setHash] = useState(location.hash) // in the address, so Back and Refresh keep the section
  useEffect(() => {
    const update = () => setHash(location.hash)
    addEventListener('hashchange', update)
    return () => removeEventListener('hashchange', update)
  }, [])
  const current = sections.find((it) => `#${it.id}` === hash) ?? sections[0]

  return (
    <div className="admin">
      <aside>
        <div className="brand"><img src="/favicon.svg" alt="" /> Primelife Club</div>
        <nav>
          {sections.map((it) => (
            <a key={it.id} href={`#${it.id}`} aria-current={it === current ? 'page' : undefined}>
              <svg viewBox="0 0 24 24" aria-hidden="true"><path d={it.icon} /></svg>
              {it.name}
            </a>
          ))}
        </nav>
        <button onClick={onLogOut}>Log out</button>
      </aside>

      <main>
        <header>
          <div>
            <h1>{current.name}</h1>
            <p className="soft">{current.id === 'overview' ? `Hello, ${admin.name}! ` : ''}{current.about}</p>
          </div>
          {current.period !== false && <label>
            {current.id === 'users' ? 'Joined' : 'Period'}
            <select value={days} onChange={(e) => setDays(e.target.value)}>
              <option value="">All time</option>
              <option value="1">Today</option>
              <option value="7">Last 7 days</option>
              <option value="30">Last 30 days</option>
            </select>
          </label>}
        </header>
        <current.Section from={startOf(days)} />
      </main>
    </div>
  )
}
