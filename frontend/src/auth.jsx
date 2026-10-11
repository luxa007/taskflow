import { createContext, useContext, useEffect, useState } from 'react'
import { api, setToken, clearToken, getToken } from './api'

const AuthContext = createContext(null)
export const useAuth = () => useContext(AuthContext)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(!!getToken())

  useEffect(() => {
    if (!getToken()) return
    api('/api/users/me')
      .then(setUser)
      .catch(() => clearToken())
      .finally(() => setLoading(false))
  }, [])

  async function signIn(path, body) {
    const r = await api(path, { method: 'POST', body })
    setToken(r.token)
    setUser(await api('/api/users/me'))
  }

  const login = (email, password) => signIn('/api/auth/login', { email, password })
  const register = (email, password, fullName) =>
    signIn('/api/auth/register', { email, password, fullName })

  function logout() {
    clearToken()
    setUser(null)
  }

  return (
    <AuthContext.Provider value={{ user, loading, login, register, logout }}>
      {children}
    </AuthContext.Provider>
  )
}
