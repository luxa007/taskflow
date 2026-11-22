import { useEffect, useState } from 'react'
import { api } from '../api'

export default function SubmissionHistory({ task, names }) {
  const [open, setOpen] = useState(false)
  const [items, setItems] = useState([])
  const [err, setErr] = useState('')

  useEffect(() => {
    if (!open) return
    let cancelled = false
    api(`/api/tasks/${task.id}/submissions`)
      .then((list) => {
        if (!cancelled) {
          setItems(list)
          setErr('')
        }
      })
      .catch((e) => {
        if (!cancelled) setErr(e.message)
      })
    return () => {
      cancelled = true
    }
  }, [open, task.id, task.updatedAt])

  const who = (id) => names[id] || `user ${id}`

  return (
    <div>
      <button className="link" onClick={() => setOpen(!open)}>
        {open ? 'Hide history' : 'Show history'}
      </button>
      {open && err && <p className="error">{err}</p>}
      {open && !err && items.length === 0 && <small>No submissions yet.</small>}
      {open && items.length > 0 && (
        <ul className="plain">
          {items.map((s) => (
            <li key={s.id}>
              <div>
                <strong>Submitted</strong> by {who(s.submittedBy)} on {new Date(s.submittedAt).toLocaleString()}
              </div>
              <div>Note: {s.note || '(none)'}</div>
              <div>
                {s.decision ? (
                  <>
                    <span className="tag">{s.decision}</span> by {who(s.reviewedBy)}
                    {s.reviewComment && <> — {s.reviewComment}</>}
                  </>
                ) : (
                  <small>Awaiting review</small>
                )}
              </div>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
