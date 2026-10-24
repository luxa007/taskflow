import { Navigate, Route, Routes, Link } from 'react-router-dom'
import { useAuth } from './auth'
import { useNotifications } from './notifications'
import Login from './pages/Login'
import Projects from './pages/Projects'
import ProjectDetail from './pages/ProjectDetail'
import Notifications from './pages/Notifications'
import Admin from './pages/Admin'
import MyTasks from './pages/MyTasks'

function Layout({ children }) {
  const { user, logout } = useAuth()
  const { unread } = useNotifications()
  return (
    <>
      <header className="bar">
        <Link to="/"><strong>TaskFlow</strong></Link>
        <span>
          {user.role === 'ADMIN' && (
            <>
              <Link to="/admin">Admin</Link>{' '}
            </>
          )}
          <Link to="/tasks">My tasks</Link>{' '}
          <Link to="/notifications">
            Notifications {unread > 0 && <span className="badge">{unread}</span>}
          </Link>{' '}
          {user.fullName} ({user.role}) <button onClick={logout}>Sign out</button>
        </span>
      </header>
      <main>{children}</main>
    </>
  )
}

function Protected({ children }) {
  const { user, loading } = useAuth()
  if (loading) return <p>Loading...</p>
  if (!user) return <Navigate to="/login" replace />
  return <Layout>{children}</Layout>
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route path="/" element={<Protected><Projects /></Protected>} />
      <Route path="/projects/:id" element={<Protected><ProjectDetail /></Protected>} />
      <Route path="/notifications" element={<Protected><Notifications /></Protected>} />
      <Route path="/admin" element={<Protected><Admin /></Protected>} />
      <Route path="/tasks" element={<Protected><MyTasks /></Protected>} />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}
