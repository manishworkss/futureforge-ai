import { useEffect } from 'react'
import { useNavigate, useLocation } from 'react-router-dom'
import { setAuthTokens } from '@/lib/api'

export const OAuth2RedirectHandler = () => {
  const navigate = useNavigate()
  const location = useLocation()

  useEffect(() => {
    // Parse URL fragment first (preferred) with query fallback
    const hashParams = new URLSearchParams(location.hash.replace(/^#/, ''))
    const searchParams = new URLSearchParams(location.search)
    const token = hashParams.get('token') || searchParams.get('token')
    const refreshToken = hashParams.get('refreshToken') || searchParams.get('refreshToken')
    const error = hashParams.get('error') || searchParams.get('error')

    // Scrub sensitive tokens from browser history immediately
    if (window.location.hash || window.location.search) {
      window.history.replaceState(null, '', window.location.pathname)
    }

    if (token) {
      setAuthTokens(token, refreshToken)
      navigate('/dashboard', { replace: true })
    } else {
      navigate('/auth/login', { replace: true, state: { error: error || 'Google sign-in failed. Please try again.' } })
    }
  }, [location, navigate])

  return (
    <div className="flex items-center justify-center min-h-screen bg-slate-50 dark:bg-slate-950">
      <div className="flex flex-col items-center space-y-4">
        <div className="animate-spin rounded-full h-8 w-8 border-b-2 border-blue-600"></div>
        <p className="text-slate-500 dark:text-slate-400 font-medium">Authenticating...</p>
      </div>
    </div>
  )
}

export default OAuth2RedirectHandler
