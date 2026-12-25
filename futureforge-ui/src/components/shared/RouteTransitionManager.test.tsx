import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter, Routes, Route, Link } from 'react-router-dom';
import { RouteTransitionManager } from './RouteTransitionManager';

function TestApp() {
  return (
    <MemoryRouter initialEntries={['/page-one']}>
      <RouteTransitionManager />
      <nav>
        <Link to="/page-two">Go Page Two</Link>
        <Link to="/page-one#features">Go Features</Link>
      </nav>
      <Routes>
        <Route
          path="/page-one"
          element={
            <div>
              <h1>Page One</h1>
              <section id="features">Features Section</section>
            </div>
          }
        />
        <Route path="/page-two" element={<h1>Page Two</h1>} />
      </Routes>
    </MemoryRouter>
  );
}

describe('RouteTransitionManager', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('scrolls window back to top immediately when navigating between pages', async () => {
    const scrollToSpy = vi.spyOn(window, 'scrollTo').mockImplementation(() => {});

    render(<TestApp />);
    scrollToSpy.mockClear();

    fireEvent.click(screen.getByRole('link', { name: /go page two/i }));
    await screen.findByRole('heading', { name: /page two/i });

    await waitFor(() => {
      expect(scrollToSpy).toHaveBeenCalledWith({ top: 0, left: 0, behavior: 'auto' });
    });
  });

  it('smoothly scrolls to hash targets when navigating to a section link', async () => {
    const scrollIntoViewMock = vi.fn();
    Element.prototype.scrollIntoView = scrollIntoViewMock;

    render(<TestApp />);
    fireEvent.click(screen.getByRole('link', { name: /go features/i }));

    await waitFor(() => {
      expect(scrollIntoViewMock).toHaveBeenCalledWith({ behavior: 'smooth', block: 'start' });
    });
  });
});
