import { useState } from 'react'
import { api, setToken, clearToken, getToken } from './api'

export default function App() {
  const [email, setEmail] = useState('admin@taskflow.dev')
  const [password, setPassword] = useState('ChangeMe123!')
  const [signedIn, setSignedIn] = useState(!!getToken())
  const [me, setMe] = useState(null)
  const [projects, setProjects] = useState([])
  const [error, setError] = useState('')

  async function load() {
    setMe(await api('/api/users/me'))
    setProjects(await api('/api/projects'))
  }

  async function login(e) {
    e.preventDefault()
    setError('')
    try {
      const r = await api('/api/auth/login', { method: 'POST', body: { email, password } })
      setToken(r.token)
      setSignedIn(true)
      await load()
    } catch (err) {
      setError(err.message)
    }
  }

  function logout() {
    clearToken()
    setSignedIn(false)
    setMe(null)
    setProjects([])
  }

  if (!signedIn) {
    return (
      <form onSubmit={login} style={{ maxWidth: 320, margin: '4rem auto', display: 'grid', gap: 8 }}>
        <h1>TaskFlow</h1>
        <input value={email} onChange={(e) => setEmail(e.target.value)} placeholder="Email" />
        <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} placeholder="Password" />
        <button type="submit">Sign in</button>
        {error && <p style={{ color: 'crimson' }}>{error}</p>}
      </form>
    )
  }

  return (
    <div style={{ maxWidth: 640, margin: '2rem auto' }}>
      <h1>TaskFlow</h1>
      <button onClick={load}>Load</button> <button onClick={logout}>Sign out</button>
      {me && <p>Signed in as {me.fullName} ({me.role})</p>}
      <h2>Projects</h2>
      <ul>{projects.map((p) => <li key={p.id}>{p.name}</li>)}</ul>
      {projects.length === 0 && <p>No projects yet.</p>}
    </div>
  )
}
