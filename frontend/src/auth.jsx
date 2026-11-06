import { createContext, useContext, useEffect, useState } from 'react'
import { api, setToken, clearToken, getToken, UNAUTHORIZED_EVENT } from './api'

const AuthContext = createContext(null)
// eslint-disable-next-line react-refresh/only-export-components
export const useAuth = () => useContext(AuthContext)

export const FLASH_KEY = 'taskflow.flash'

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

  // api.js fires this on any 401 with a token; Protected then redirects to /login.
  useEffect(() => {
    const onUnauthorized = () => {
      try {
        sessionStorage.setItem(FLASH_KEY, 'Session expired. Please sign in again.')
      } catch {
        // storage unavailable: the redirect still works, just without the message
      }
      setUser(null)
    }
    window.addEventListener(UNAUTHORIZED_EVENT, onUnauthorized)
    return () => window.removeEventListener(UNAUTHORIZED_EVENT, onUnauthorized)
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
