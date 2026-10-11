import { useState } from 'react'
import { Navigate } from 'react-router-dom'
import { useAuth } from '../auth'

export default function Login() {
  const { user, login, register } = useAuth()
  const [mode, setMode] = useState('login')
  const [fullName, setFullName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')

  if (user) return <Navigate to="/" replace />

  async function submit(e) {
    e.preventDefault()
    setError('')
    try {
      if (mode === 'login') await login(email, password)
      else await register(email, password, fullName)
    } catch (err) {
      setError(err.message)
    }
  }

  return (
    <form onSubmit={submit} className="card narrow">
      <h1>TaskFlow</h1>
      <h2>{mode === 'login' ? 'Sign in' : 'Create an employee account'}</h2>
      {mode === 'register' && (
        <input value={fullName} onChange={(e) => setFullName(e.target.value)} placeholder="Full name" required />
      )}
      <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} placeholder="Email" required />
      <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} placeholder="Password" required />
      <button type="submit">{mode === 'login' ? 'Sign in' : 'Register'}</button>
      {error && <p className="error">{error}</p>}
      <button type="button" className="link" onClick={() => setMode(mode === 'login' ? 'register' : 'login')}>
        {mode === 'login' ? 'New here? Register' : 'Have an account? Sign in'}
      </button>
    </form>
  )
}
