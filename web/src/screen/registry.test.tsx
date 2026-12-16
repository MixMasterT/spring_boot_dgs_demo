import { render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import type { Show, UiComponent } from '../graphql';
import { RenderComponent } from './registry';

const bluey: Show = {
  id: '1',
  title: 'Bluey',
  releaseYear: 2018,
  genre: 'Kids & Family',
  rating: 'TV_Y',
  description: 'A playful puppy.',
};

/**
 * The client half of the server-driven UI contract: draw what the server sends,
 * and survive component types this client doesn't know yet.
 */
describe('RenderComponent', () => {
  it('renders a known component type with the data the server sent', () => {
    const row: UiComponent = { __typename: 'ShowRow', id: 'row:kids-family', title: 'Kids & Family', shows: [bluey] };

    render(<RenderComponent component={row} onChange={() => {}} />);

    expect(screen.getByRole('heading', { name: 'Kids & Family' })).toBeInTheDocument();
    expect(screen.getByText('Bluey')).toBeInTheDocument();
  });

  it('skips an unknown component type instead of crashing', () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {});
    // A component the server might add after this client was built.
    const future: UiComponent = { __typename: 'CountdownTimer', id: 'countdown' };

    const { container } = render(<RenderComponent component={future} onChange={() => {}} />);

    expect(container).toBeEmptyDOMElement();
    expect(warn).toHaveBeenCalledWith(expect.stringContaining('CountdownTimer'));
    warn.mockRestore();
  });
});
