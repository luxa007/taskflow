import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { api } from '../api'
import { useAuth } from '../auth'
import { usePolling } from '../usePolling'
import SubmissionHistory from './SubmissionHistory'

function TaskCard({ task, project, me, names, isManager, act }) {
  const [assignee, setAssignee] = useState('')
  const [note, setNote] = useState('')
  const [comment, setComment] = useState('')
  const isAssignee = task.assignedUserId === me
  const base = `/api/tasks/${task.id}`

  return (
    <li className="card">
      <div>
        <strong>{task.title}</strong> <span className="tag">{task.status}</span>{' '}
        <span className="tag">{task.priority}</span>
      </div>
      {task.description && <div>{task.description}</div>}
      <small>
        Assigned to: {task.assignedUserId ? names[task.assignedUserId] || `user ${task.assignedUserId}` : 'nobody'}
      </small>
      {task.status !== 'TODO' && <SubmissionHistory task={task} names={names} />}

      {isManager && task.status === 'TODO' && (
        <div className="row">
          <select value={assignee} onChange={(e) => setAssignee(e.target.value)}>
            <option value="">Assign to...</option>
            {project.memberIds.map((m) => (
              <option key={m} value={m}>{names[m] || `user ${m}`}</option>
            ))}
          </select>
          <button disabled={!assignee} onClick={() => act(`${base}/assign/${assignee}`)}>Assign</button>
        </div>
      )}

      {isAssignee && task.status === 'TODO' && <button onClick={() => act(`${base}/start`)}>Start</button>}

      {isAssignee && task.status === 'IN_PROGRESS' && (
        <div className="row">
          <input value={note} onChange={(e) => setNote(e.target.value)} placeholder="Note (optional)" />
          <button onClick={() => act(`${base}/submit`, note ? { note } : undefined)}>Submit for review</button>
        </div>
      )}

      {isManager && task.status === 'SUBMITTED' && (
        <div className="row">
          <button onClick={() => act(`${base}/approve`)}>Approve</button>
          <input value={comment} onChange={(e) => setComment(e.target.value)} placeholder="What needs to change?" />
          <button disabled={!comment.trim()} onClick={() => act(`${base}/request-changes`, { comment })}>
            Request changes
          </button>
        </div>
      )}
    </li>
  )
}

export default function ProjectDetail() {
  const { id } = useParams()
  const { user } = useAuth()
  const me = user.id ?? user.userId
  const [project, setProject] = useState(null)
  const [tasks, setTasks] = useState([])
  const [names, setNames] = useState({})
  const [error, setError] = useState('')
  const [q, setQ] = useState('')
  const [matches, setMatches] = useState([])
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [priority, setPriority] = useState('MEDIUM')
  const [newName, setNewName] = useState('')
  const [newEmail, setNewEmail] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [created, setCreated] = useState('')

  const isManager = !!project && project.managerId === me

  const load = useCallback(async () => {
    try {
      const p = await api(`/api/projects/${id}`)
      const t = await api(`/api/tasks?projectId=${id}`)
      const ids = [...new Set([...p.memberIds, ...t.map((x) => x.assignedUserId).filter(Boolean)])]
      const list = ids.length ? await api(`/api/users/names?ids=${ids.join(',')}`) : []
      setProject(p)
      setTasks(t)
      setNames(Object.fromEntries(list.map((u) => [u.id, u.fullName])))
      setError('')
    } catch (e) {
      setError(e.message)
    }
  }, [id])
  usePolling(load)

  useEffect(() => {
    // load() sets state only after the fetch resolves, never synchronously
    // eslint-disable-next-line react-hooks/set-state-in-effect
    load()
  }, [load])

  async function act(path, body, method = 'POST') {
    try {
      await api(path, { method, body })
      await load()
    } catch (e) {
      setError(e.message)
    }
  }

  async function search(e) {
    e.preventDefault()
    try {
      setMatches(await api(`/api/users/search?q=${encodeURIComponent(q)}`))
    } catch (err) {
      setError(err.message)
    }
  }

  async function createMember(e) {
    e.preventDefault()
    setCreated('')
    try {
      // /register returns a token for the NEW user. api() never stores tokens, so the manager stays signed in.
      const reg = await api('/api/auth/register', {
        method: 'POST',
        body: { fullName: newName.trim(), email: newEmail.trim(), password: newPassword },
      })
      await api(`/api/projects/${id}/members/${reg.userId}`, { method: 'POST' })
      setCreated(`${newName.trim()} was created and added to the project.`)
      setNewName('')
      setNewEmail('')
      setNewPassword('')
      setError('')
      await load()
    } catch (err) {
      setError(err.message)
    }
  }

  async function addTask(e) {
    e.preventDefault()
    await act('/api/tasks', { projectId: Number(id), title, description: description.trim() || null, priority })
    setTitle('')
    setDescription('')
  }

  if (!project) return <p>{error || 'Loading...'}</p>

  return (
    <div>
      <Link to="/">&larr; Projects</Link>
      <h2>
        {project.name} <span className="tag">{project.status}</span>
      </h2>
      <p>{project.description}</p>
      {error && <p className="error">{error}</p>}

      <h3>Members</h3>
      <ul className="plain">
        {project.memberIds.map((m) => (
          <li key={m} className="row">
            <span>
              {names[m] || `user ${m}`}
              {m === project.managerId && ' (manager)'}
            </span>
            {isManager && m !== project.managerId && (
              <button className="link" onClick={() => act(`/api/projects/${id}/members/${m}`, undefined, 'DELETE')}>
                remove
              </button>
            )}
          </li>
        ))}
      </ul>
      {isManager && (
        <form onSubmit={search} className="card">
          <div className="row">
            <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Find a user (name or email, 2+ letters)" />
            <button type="submit">Search</button>
          </div>
          {matches.map((u) => (
            <div key={u.id} className="row">
              <span>{u.fullName} ({u.email})</span>
              {project.memberIds.includes(u.id) ? (
                <small>already a member</small>
              ) : (
                <button type="button" onClick={() => act(`/api/projects/${id}/members/${u.id}`)}>Add</button>
              )}
            </div>
          ))}
        </form>
      )}

      {isManager && (
        <form onSubmit={createMember} className="card">
          <h4>Create a new member</h4>
          <input value={newName} onChange={(e) => setNewName(e.target.value)} placeholder="Full name" required maxLength={100} />
          <input type="email" value={newEmail} onChange={(e) => setNewEmail(e.target.value)} placeholder="Email" required />
          <input type="password" value={newPassword} onChange={(e) => setNewPassword(e.target.value)} placeholder="Password (8+ characters)" required minLength={8} maxLength={72} />
          <button type="submit">Create and add</button>
          {created && <small>{created}</small>}
        </form>
      )}

      <h3>Tasks</h3>
      {tasks.length === 0 && <p>No tasks yet.</p>}
      <ul className="list">
        {tasks.map((t) => (
          <TaskCard key={t.id} task={t} project={project} me={me} names={names} isManager={isManager} act={act} />
        ))}
      </ul>
      {isManager && (
        <form onSubmit={addTask} className="card">
          <h4>New task</h4>
          <input value={title} onChange={(e) => setTitle(e.target.value)} placeholder="Title" required />
          <textarea value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Instructions (optional)" rows={3} maxLength={2000} />
          <select value={priority} onChange={(e) => setPriority(e.target.value)}>
            <option>LOW</option>
            <option>MEDIUM</option>
            <option>HIGH</option>
          </select>
          <button type="submit">Create task</button>
        </form>
      )}
    </div>
  )
}
