import { describe, it, expect } from 'vitest'
import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { Navbar } from './Navbar'

describe('Navbar portal links', () => {
  it('links Recruiter Portal and Student Workspace directly to their pages', () => {
    render(
      <MemoryRouter>
        <Navbar />
      </MemoryRouter>
    )

    expect(screen.getByRole('link', { name: /recruiter portal/i })).toHaveAttribute(
      'href',
      '/recruiter-portal'
    )
    expect(screen.getByRole('link', { name: /student workspace/i })).toHaveAttribute(
      'href',
      '/student-workspace'
    )
  })
})
