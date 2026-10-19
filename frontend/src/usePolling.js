import { useEffect, useRef } from 'react'

// Calls fn every `ms` milliseconds while the tab is visible, and when the tab regains focus.
export function usePolling(fn, ms = 5000) {
  const saved = useRef(fn)
  useEffect(() => {
    saved.current = fn
  })
  useEffect(() => {
    const run = () => {
      if (!document.hidden) saved.current()
    }
    const timer = setInterval(run, ms)
    window.addEventListener('focus', run)
    return () => {
      clearInterval(timer)
      window.removeEventListener('focus', run)
    }
  }, [ms])
}
