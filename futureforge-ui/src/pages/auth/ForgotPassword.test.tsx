import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { ForgotPassword } from './ForgotPassword'
import api from '@/lib/api'

vi.mock('sonner', () => ({
  toast: {
    success: vi.fn(),
    error: vi.fn(),
  },
}))

describe('ForgotPassword page', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
  })

  it('sends reset OTP and transitions to reset password form', async () => {
    const postSpy = vi.spyOn(api, 'post').mockResolvedValue({ data: { success: true } })

    const { container } = render(
      <MemoryRouter initialEntries={['/forgot-password']}>
        <Routes>
          <Route path="/forgot-password" element={<ForgotPassword />} />
          <Route path="/auth/login" element={<div>Login View</div>} />
        </Routes>
      </MemoryRouter>
    )

    fireEvent.change(screen.getByLabelText(/email address/i), {
      target: { value: 'user@futureforge.ai' },
    })
    fireEvent.click(screen.getByRole('button', { name: /send reset code/i }))

    await waitFor(() => {
      expect(screen.getByText(/enter verification code/i)).toBeInTheDocument()
    })
    expect(postSpy).toHaveBeenCalledWith('/api/auth/forgot-password', { email: 'user@futureforge.ai' })

    const otpInput = container.querySelector('input[maxlength="6"]') as HTMLInputElement
    fireEvent.change(otpInput, { target: { value: '123456' } })
    fireEvent.change(screen.getByLabelText(/^new password$/i), {
      target: { value: 'NewStrong123!' },
    })
    fireEvent.change(screen.getByLabelText(/confirm new password/i), {
      target: { value: 'NewStrong123!' },
    })
    fireEvent.click(screen.getByRole('button', { name: /update password/i }))

    await waitFor(() => {
      expect(screen.getByText('Login View')).toBeInTheDocument()
    })
    expect(postSpy).toHaveBeenCalledWith('/api/auth/reset-password', {
      email: 'user@futureforge.ai',
      otp: '123456',
      newPassword: 'NewStrong123!',
      confirmPassword: 'NewStrong123!',
    })
  })
})
