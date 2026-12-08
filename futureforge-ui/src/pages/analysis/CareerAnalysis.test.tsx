import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { CareerAnalysis } from './CareerAnalysis'
import api from '@/lib/api'

vi.mock('sonner', () => ({
  toast: {
    success: vi.fn(),
    error: vi.fn(),
  },
}))

describe('CareerAnalysis switcher and deletion', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
  })

  it('allows switching between saved analyses and deleting the active analysis', async () => {
    vi.spyOn(api, 'get').mockResolvedValueOnce({
      data: {
        data: [
          {
            id: 10,
            analysisInput: 'Cloud Platform Engineer',
            careerFitScore: '86/100',
            analysisResult: 'Strong Kubernetes and Docker profile.',
            strengths: '["Docker","Linux"]',
            weaknesses: '["Terraform"]',
            recommendations: '["Learn Terraform","Build EKS cluster"]',
          },
          {
            id: 9,
            analysisInput: 'Backend Systems Engineer',
            careerFitScore: '79/100',
            analysisResult: 'Solid Java fundamentals.',
            strengths: '["Java"]',
            weaknesses: '["Kafka"]',
            recommendations: '["Study Kafka"]',
          },
        ],
      },
    })
    const deleteSpy = vi.spyOn(api, 'delete').mockResolvedValueOnce({ data: { success: true } })

    render(
      <MemoryRouter>
        <CareerAnalysis />
      </MemoryRouter>
    )

    await waitFor(() => {
      expect(screen.getByText(/strong kubernetes and docker profile/i)).toBeInTheDocument()
    })

    const select = screen.getByLabelText(/select saved career analysis/i)
    fireEvent.change(select, { target: { value: '9' } })
    expect(screen.getByText(/solid java fundamentals/i)).toBeInTheDocument()

    fireEvent.click(screen.getByRole('button', { name: /delete career analysis/i }))

    await waitFor(() => {
      expect(deleteSpy).toHaveBeenCalledWith('/api/career/analyses/9')
      expect(screen.getByText(/strong kubernetes and docker profile/i)).toBeInTheDocument()
    })
  })
})
