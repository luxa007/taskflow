import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import { usePolling } from '../usePolling'

const ORDER = ['TODO', 'IN_PROGRESS', 'SUBMITTED', 'DONE']
const fmt = (t) => (t ? new Date(t).toLocaleString() : '')

function History({ taskId }) {
  const [items, setItems] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    api(`/api/tasks/${taskId}/submissions`).then(setItems).catch((e) => setError(e.message))
  }, [taskId])

  if (error) return <p className="error">{error}</p>
  if (!items) return <small>Loading history...</small>
  if (items.length === 0) return <small>No submissions yet.</small>
  return (
    <ul className="plain">
      {items.map((s) => (
        <li key={s.id}>
          <small>
            Submitted {fmt(s.submittedAt)}
            {s.note ? ` - "${s.note}"` : ''} -{' '}
            <strong>{s.decision ?? 'awaiting review'}</strong>
            {s.reviewedAt ? ` on ${fmt(s.reviewedAt)}` : ''}
            {s.reviewComment ? ` - "${s.reviewComment}"` : ''}
          </small>
        </li>
      ))}
    </ul>
  )
}

export default function MyTasks() {
  const [tasks, setTasks] = useState([])
  const [projects, setProjects] = useState({})
  const [open, setOpen] = useState(null)
  const [error, setError] = useState('')

  const load = useCallback(async () => {
    try {
      const [t, p] = await Promise.all([api('/api/tasks/mine'), api('/api/projects')])
      setTasks(t)
      setProjects(Object.fromEntries(p.map((x) => [x.id, x.name])))
      setError('')
    } catch (e) {
      setError(e.message)
    }
  }, [])
  usePolling(load)

  useEffect(() => {
    // load() sets state only after the fetch resolves, never synchronously
    // eslint-disable-next-line react-hooks/set-state-in-effect
    load()
  }, [load])

  const sorted = [...tasks].sort((a, b) => ORDER.indexOf(a.status) - ORDER.indexOf(b.status))

  return (
    <div>
      <h2>My tasks</h2>
      {error && <p className="error">{error}</p>}
      {sorted.length === 0 && !error && <p>Nothing assigned to you yet.</p>}
      <ul className="list">
        {sorted.map((t) => (
          <li key={t.id} className="card">
            <strong>{t.title}</strong>
            <span>
              <span className="tag">{t.status}</span> <span className="tag">{t.priority}</span>
            </span>
            <div>
              <small>
                <Link to={`/projects/${t.projectId}`}>{projects[t.projectId] || `Project ${t.projectId}`}</Link>
                {t.dueDate ? ` - due ${t.dueDate}` : ''}
              </small>
            </div>
            {t.description && <div>{t.description}</div>}
            <div>
              <button className="link" onClick={() => setOpen(open === t.id ? null : t.id)}>
                {open === t.id ? 'Hide history' : 'History'}
              </button>
              {open === t.id && <History taskId={t.id} />}
            </div>
          </li>
        ))}
      </ul>
    </div>
  )
}
