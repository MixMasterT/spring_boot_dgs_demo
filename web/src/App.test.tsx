import { render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import App from './App';

/** Make every fetch() answer with this status and JSON body (no backend involved). */
function apiResponds(status: number, body: unknown = {}) {
  const response = { status, ok: status >= 200 && status < 300, json: async () => body };
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(response));
}

afterEach(() => {
  vi.unstubAllGlobals();
});

/** App asks the server "who am I?" and picks a screen from the answer. */
describe('App', () => {
  it('shows the sign-in screen when the API answers 401', async () => {
    apiResponds(401);

    render(<App />);

    expect(await screen.findByRole('link', { name: 'Sign in' })).toHaveAttribute('href', '/login');
  });

  it('shows a retry screen when the API is unavailable', async () => {
    apiResponds(502); // what the proxy answers when Spring isn't reachable

    render(<App />);

    expect(await screen.findByText('The service is unavailable. Please try again later.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Try again' })).toBeInTheDocument();
  });

  it("shows \"Who's watching?\" when no profile is selected yet", async () => {
    apiResponds(200, {
      data: {
        viewer: {
          household: {
            id: '1',
            name: 'Rivera Household',
            profiles: [
              { id: '1', displayName: 'Maria', profileType: 'ADULT', maxRating: null, avatarKey: 'red-fox', pinProtected: true },
              { id: '4', displayName: 'Leo', profileType: 'CHILD', maxRating: 'TV_Y7', avatarKey: 'orange-tiger', pinProtected: false },
            ],
          },
          activeProfile: null,
        },
      },
    });

    render(<App />);

    expect(await screen.findByRole('heading', { name: "Who's watching?" })).toBeInTheDocument();
    expect(screen.getByText('Maria')).toBeInTheDocument();
    expect(screen.getByText('Leo')).toBeInTheDocument();
  });
});
