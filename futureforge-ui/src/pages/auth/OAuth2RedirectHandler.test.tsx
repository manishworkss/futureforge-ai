import { describe, it, expect, beforeEach } from 'vitest'
import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom'
import { OAuth2RedirectHandler } from './OAuth2RedirectHandler'

const LoginProbe = () => {
  const location = useLocation()
  const stateError = (location.state as { error?: string } | null)?.error
  return <div data-testid="login-error">{stateError}</div>
}

describe('OAuth2RedirectHandler', () => {
  beforeEach(() => {
    localStorage.clear()
  })

  it('extracts access and refresh tokens from URL fragment and navigates to dashboard', async () => {
    render(
      <MemoryRouter initialEntries={['/oauth2/redirect#token=oauth-access&refreshToken=oauth-refresh']}>
        <Routes>
          <Route path="/oauth2/redirect" element={<OAuth2RedirectHandler />} />
          <Route path="/dashboard" element={<div>Dashboard Ready</div>} />
        </Routes>
      </MemoryRouter>
    )

    await waitFor(() => {
      expect(screen.getByText('Dashboard Ready')).toBeInTheDocument()
    })

    expect(localStorage.getItem('accessToken')).toBe('oauth-access')
    expect(localStorage.getItem('refreshToken')).toBe('oauth-refresh')
  })

  it('redirects to login with error state when #error fragment is present', async () => {
    render(
      <MemoryRouter initialEntries={['/oauth2/redirect#error=Account%20not%20verified']}>
        <Routes>
          <Route path="/oauth2/redirect" element={<OAuth2RedirectHandler />} />
          <Route path="/auth/login" element={<LoginProbe />} />
        </Routes>
      </MemoryRouter>
    )

    await waitFor(() => {
      expect(screen.getByTestId('login-error')).toHaveTextContent('Account not verified')
    })
    expect(localStorage.getItem('accessToken')).toBeNull()
  })
})
