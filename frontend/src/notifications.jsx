import { createContext, useCallback, useContext, useEffect, useState } from 'react'
import { api } from './api'
import { useAuth } from './auth'
import { usePolling } from './usePolling'

const NotificationsContext = createContext(null)
// eslint-disable-next-line react-refresh/only-export-components
export const useNotifications = () => useContext(NotificationsContext)

// eslint-disable-next-line react-refresh/only-export-components
export const isRead = (n) => n.read ?? n.isRead ?? !!n.readAt

export function NotificationsProvider({ children }) {
  const { user } = useAuth()
  const [items, setItems] = useState([])
  const [error, setError] = useState(null)

  const load = useCallback(async () => {
    if (!user) return
    try {
      const data = await api('/api/notifications')
      setItems(Array.isArray(data) ? data : (data?.content ?? []))
      setError(null)
    } catch (e) {
      setError(e.message)
    }
  }, [user])

  useEffect(() => {
    // load() sets state only after the fetch resolves, never synchronously
    // eslint-disable-next-line react-hooks/set-state-in-effect
    if (user) load()
    else setItems([])
  }, [user, load])

  usePolling(load, 5000)

  async function markRead(id) {
    const previous = items
    setItems((cur) => cur.map((n) => (n.id === id ? { ...n, read: true, isRead: true } : n)))
    try {
      await api(`/api/notifications/${id}/read`, { method: 'PATCH' })
    } catch (e) {
      setItems(previous)
      setError(e.message)
    }
  }

  const unread = items.filter((n) => !isRead(n)).length

  return (
    <NotificationsContext.Provider value={{ items, unread, error, markRead, reload: load }}>
      {children}
    </NotificationsContext.Provider>
  )
}
