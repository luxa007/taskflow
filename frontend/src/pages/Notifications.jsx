import { isRead, useNotifications } from '../notifications'

const textOf = (n) => n.message ?? n.title ?? n.eventType ?? n.type ?? 'Notification'
const timeOf = (n) => {
  const t = n.createdAt ?? n.created_at ?? n.timestamp
  return t ? new Date(t).toLocaleString() : ''
}

export default function Notifications() {
  const { items, unread, error, markRead } = useNotifications()
  return (
    <section>
      <h2>Notifications {unread > 0 && <span className="badge">{unread} unread</span>}</h2>
      {error && <p className="error">{error}</p>}
      {items.length === 0 && !error && <p>No notifications yet.</p>}
      <ul className="notifications">
        {items.map((n) => (
          <li key={n.id} className={isRead(n) ? 'read' : 'unread'}>
            <div>
              <div>{textOf(n)}</div>
              <small>{timeOf(n)}</small>
            </div>
            {!isRead(n) && <button onClick={() => markRead(n.id)}>Mark as read</button>}
          </li>
        ))}
      </ul>
    </section>
  )
}
