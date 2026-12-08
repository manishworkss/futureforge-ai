import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { OtpVerification } from './OtpVerification'
import api from '@/lib/api'

vi.mock('sonner', () => ({
  toast: {
    success: vi.fn(),
    error: vi.fn(),
  },
}))

describe('OtpVerification page', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
    localStorage.clear()
  })

  it('redirects back to register when opened without email navigation state', async () => {
    render(
      <MemoryRouter initialEntries={['/auth/otp']}>
        <Routes>
          <Route path="/auth/otp" element={<OtpVerification />} />
          <Route path="/auth/register" element={<div>Register Form</div>} />
        </Routes>
      </MemoryRouter>
    )

    await waitFor(() => {
      expect(screen.getByText('Register Form')).toBeInTheDocument()
    })
  })

  it('verifies OTP and stores access and refresh tokens', async () => {
    const postSpy = vi.spyOn(api, 'post').mockResolvedValueOnce({
      data: {
        data: {
          token: 'verified-access-jwt',
          refreshToken: 'verified-refresh-jwt',
        },
      },
    })

    const { container } = render(
      <MemoryRouter
        initialEntries={[
          {
            pathname: '/auth/otp',
            state: { email: 'newuser@futureforge.ai', fullName: 'New User', password: 'Password123!' },
          },
        ]}
      >
        <Routes>
          <Route path="/auth/otp" element={<OtpVerification />} />
          <Route path="/dashboard" element={<div>Dashboard Workspace</div>} />
        </Routes>
      </MemoryRouter>
    )

    const otpInput = container.querySelector('input[maxlength="6"]') as HTMLInputElement
    fireEvent.change(otpInput, { target: { value: '654321' } })
    fireEvent.click(screen.getByRole('button', { name: /verify account/i }))

    await waitFor(() => {
      expect(screen.getByText('Dashboard Workspace')).toBeInTheDocument()
    })
    expect(postSpy).toHaveBeenCalledWith('/api/auth/verify-otp', {
      email: 'newuser@futureforge.ai',
      otp: '654321',
      fullName: 'New User',
      password: 'Password123!',
      confirmPassword: 'Password123!',
    })
    expect(localStorage.getItem('accessToken')).toBe('verified-access-jwt')
    expect(localStorage.getItem('refreshToken')).toBe('verified-refresh-jwt')
  })
})
