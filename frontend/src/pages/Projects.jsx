import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import { useAuth } from '../auth'
import { usePolling } from '../usePolling'

export default function Projects() {
  const { user } = useAuth()
  const [projects, setProjects] = useState([])
  const [name, setName] = useState('')
  const [description, setDescription] = useState('')
  const [error, setError] = useState('')
  const canCreate = user.role === 'PROJECT_MANAGER' || user.role === 'ADMIN'

  const load = () => api('/api/projects').then(setProjects).catch((e) => setError(e.message))
  usePolling(load)
  useEffect(() => {
    load()
  }, [])

  async function create(e) {
    e.preventDefault()
    setError('')
    try {
      await api('/api/projects', { method: 'POST', body: { name, description } })
      setName('')
      setDescription('')
      await load()
    } catch (err) {
      setError(err.message)
    }
  }

  return (
    <div>
      <h2>Projects</h2>
      {error && <p className="error">{error}</p>}
      {projects.length === 0 && <p>No projects yet.</p>}
      <ul className="list">
        {projects.map((p) => (
          <li key={p.id} className="card">
            <Link to={`/projects/${p.id}`}><strong>{p.name}</strong></Link> <span className="tag">{p.status}</span>
            <div>{p.description}</div>
            <small>{p.memberIds.length} member(s)</small>
          </li>
        ))}
      </ul>
      {canCreate && (
        <form onSubmit={create} className="card">
          <h3>New project</h3>
          <input value={name} onChange={(e) => setName(e.target.value)} placeholder="Name" required />
          <input value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Description" />
          <button type="submit">Create project</button>
        </form>
      )}
    </div>
  )
}
