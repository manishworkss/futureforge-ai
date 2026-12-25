import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { Login } from './Login'
import api from '@/lib/api'

vi.mock('sonner', () => ({
  toast: {
    success: vi.fn(),
    error: vi.fn(),
  },
}))

describe('Login page', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
    localStorage.clear()
  })

  it('displays session expired notice when ?expired=true is present', () => {
    render(
      <MemoryRouter initialEntries={['/auth/login?expired=true']}>
        <Routes>
          <Route path="/auth/login" element={<Login />} />
        </Routes>
      </MemoryRouter>
    )

    expect(screen.getByRole('alert')).toHaveTextContent(
      'Your session has expired. Please sign in again.'
    )
  })

  it('displays router state error from OAuth2 failures', () => {
    render(
      <MemoryRouter
        initialEntries={[
          { pathname: '/auth/login', state: { error: 'Google sign-in failed. Please try again.' } },
        ]}
      >
        <Routes>
          <Route path="/auth/login" element={<Login />} />
        </Routes>
      </MemoryRouter>
    )

    expect(screen.getByRole('alert')).toHaveTextContent('Google sign-in failed. Please try again.')
  })

  it('submits credentials, stores access and refresh tokens, and navigates to dashboard', async () => {
    vi.spyOn(api, 'post').mockResolvedValueOnce({
      data: {
        data: {
          token: 'access-jwt-123',
          refreshToken: 'refresh-jwt-456',
        },
      },
    })

    render(
      <MemoryRouter initialEntries={['/auth/login']}>
        <Routes>
          <Route path="/auth/login" element={<Login />} />
          <Route path="/dashboard" element={<div>Dashboard Workspace</div>} />
        </Routes>
      </MemoryRouter>
    )

    fireEvent.change(screen.getByLabelText(/email address/i), {
      target: { value: 'alex@futureforge.ai' },
    })
    fireEvent.change(screen.getByLabelText(/password/i), {
      target: { value: 'StrongPass123!' },
    })
    fireEvent.click(screen.getByRole('button', { name: /sign in to workspace/i }))

    await waitFor(() => {
      expect(screen.getByText('Dashboard Workspace')).toBeInTheDocument()
    })

    expect(localStorage.getItem('accessToken')).toBe('access-jwt-123')
    expect(localStorage.getItem('refreshToken')).toBe('refresh-jwt-456')
  })

  it('toggles Remember me switch and sends rememberMe: true on login', async () => {
    const postSpy = vi.spyOn(api, 'post').mockResolvedValueOnce({
      data: {
        data: {
          token: 'access-jwt-30d',
          refreshToken: 'refresh-jwt-30d',
        },
      },
    })

    render(
      <MemoryRouter initialEntries={['/auth/login']}>
        <Routes>
          <Route path="/auth/login" element={<Login />} />
          <Route path="/dashboard" element={<div>Dashboard Workspace</div>} />
        </Routes>
      </MemoryRouter>
    )

    const rememberSwitch = screen.getByRole('switch', { name: /remember me for 30 days/i })
    expect(rememberSwitch).toHaveAttribute('aria-checked', 'false')

    fireEvent.click(rememberSwitch)
    expect(rememberSwitch).toHaveAttribute('aria-checked', 'true')

    fireEvent.change(screen.getByLabelText(/email address/i), {
      target: { value: 'alex@futureforge.ai' },
    })
    fireEvent.change(screen.getByLabelText(/password/i), {
      target: { value: 'StrongPass123!' },
    })
    fireEvent.click(screen.getByRole('button', { name: /sign in to workspace/i }))

    await waitFor(() => {
      expect(postSpy).toHaveBeenCalledWith('/api/auth/login', {
        email: 'alex@futureforge.ai',
        password: 'StrongPass123!',
        rememberMe: true,
      })
    })
  })
})
