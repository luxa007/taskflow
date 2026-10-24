import { useCallback, useEffect, useState } from 'react'
import { api } from '../api'
import { useAuth } from '../auth'

const ROLES = ['EMPLOYEE', 'PROJECT_MANAGER', 'ADMIN']
const EMPTY = { fullName: '', email: '', password: '', role: 'PROJECT_MANAGER' }

export default function Admin() {
  const { user } = useAuth()
  const me = user.id ?? user.userId
  const [users, setUsers] = useState([])
  const [form, setForm] = useState(EMPTY)
  const [error, setError] = useState('')
  const [info, setInfo] = useState('')

  const load = useCallback(async () => {
    try {
      setUsers(await api('/api/users'))
    } catch (e) {
      setError(e.message)
    }
  }, [])

  useEffect(() => {
    // load() sets state only after the fetch resolves, never synchronously
    // eslint-disable-next-line react-hooks/set-state-in-effect
    load()
  }, [load])

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value })

  async function create(e) {
    e.preventDefault()
    setError('')
    setInfo('')
    try {
      const u = await api('/api/users', { method: 'POST', body: form })
      setInfo(`Created ${u.fullName} as ${u.role}.`)
      setForm(EMPTY)
      await load()
    } catch (err) {
      setError(err.message)
    }
  }

  async function changeRole(id, role) {
    setError('')
    setInfo('')
    try {
      await api(`/api/users/${id}/role`, { method: 'PATCH', body: { role } })
      setInfo('Role updated. The user keeps the old role until their current login expires.')
      await load()
    } catch (err) {
      setError(err.message)
    }
  }

  if (user.role !== 'ADMIN') return <p>Admins only.</p>

  return (
    <div>
      <h2>Admin</h2>
      {error && <p className="error">{error}</p>}
      {info && <p>{info}</p>}

      <h3>Create account</h3>
      <form onSubmit={create} className="card">
        <div className="row">
          <input value={form.fullName} onChange={set('fullName')} placeholder="Full name" required maxLength={100} />
          <input type="email" value={form.email} onChange={set('email')} placeholder="Email" required />
        </div>
        <div className="row">
          <input type="password" value={form.password} onChange={set('password')} placeholder="Password (8+ characters)" required minLength={8} maxLength={72} />
          <select value={form.role} onChange={set('role')}>
            {ROLES.map((r) => (
              <option key={r} value={r}>{r}</option>
            ))}
          </select>
          <button type="submit">Create</button>
        </div>
      </form>

      <h3>Users ({users.length})</h3>
      <ul className="list">
        {users.map((u) => (
          <li key={u.id} className="card">
            <div className="row">
              <span>
                <strong>{u.fullName}</strong> <small>{u.email}</small>
                {u.id === me && ' (you)'}
              </span>
              <select value={u.role} disabled={u.id === me} onChange={(e) => changeRole(u.id, e.target.value)}>
                {ROLES.map((r) => (
                  <option key={r} value={r}>{r}</option>
                ))}
              </select>
            </div>
          </li>
        ))}
      </ul>
    </div>
  )
}
