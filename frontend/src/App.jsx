import { Navigate, Route, Routes, Link } from 'react-router-dom'
import { useAuth } from './auth'
import Login from './pages/Login'
import Projects from './pages/Projects'
import ProjectDetail from './pages/ProjectDetail'

function Layout({ children }) {
  const { user, logout } = useAuth()
  return (
    <>
      <header className="bar">
        <Link to="/"><strong>TaskFlow</strong></Link>
        <span>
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
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}
