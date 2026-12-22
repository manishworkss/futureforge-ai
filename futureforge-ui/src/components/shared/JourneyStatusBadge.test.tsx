import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { JourneyStatusBadge } from './JourneyStatusBadge';
import { QrCodeSvg } from './QrCodeSvg';

describe('Journey shared components', () => {
  it('renders readable labels for all journey states', () => {
    const { rerender } = render(<JourneyStatusBadge state="LOCKED" />);
    expect(screen.getByText('Locked')).toBeInTheDocument();

    rerender(<JourneyStatusBadge state="REVISION_REQUIRED" />);
    expect(screen.getByText('Revision Required')).toBeInTheDocument();

    rerender(<JourneyStatusBadge state="CERTIFIED" />);
    expect(screen.getByText('Certified')).toBeInTheDocument();
  });

  it('renders an offline SVG QR code with accessible label', () => {
    const url = 'http://localhost:3000/verify/FF-2026-ABCDEF12';
    render(<QrCodeSvg value={url} size={120} />);
    const svg = screen.getByRole('img', { name: `QR code linking to ${url}` });
    expect(svg).toBeInTheDocument();
    expect(svg.querySelectorAll('rect').length).toBeGreaterThan(100);
  });
});
