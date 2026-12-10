import { useState } from 'react';
import { gql, messageOf } from '../api';
import { ratingLabel, SET_MAX_RATING, type MaturityRating, type RatingLimitSelectorComponent } from '../graphql';
import type { ComponentProps } from './registry';

/** Parent-only. The server decided this child gets a selector, and which options it has. */
export function RatingLimitSelector({ component, onChange }: ComponentProps<RatingLimitSelectorComponent>) {
  const { profile, options } = component;
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function choose(rating: MaturityRating | null) {
    setBusy(true);
    setError(null);
    try {
      await gql(SET_MAX_RATING, { profileId: profile.id, rating });
      onChange(); // refetch the screen: the server rebuilds it with the new limit
    } catch (e) {
      setError(messageOf(e));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="control">
      <span className="control-label">Maturity limit</span>
      <div className="segmented" role="group" aria-label={`Maturity limit for ${profile.displayName}`}>
        {options.map((rating) => (
          <button
            key={rating}
            disabled={busy}
            aria-pressed={profile.maxRating === rating}
            onClick={() => void choose(rating)}
          >
            {ratingLabel(rating)}
          </button>
        ))}
        <button disabled={busy} aria-pressed={profile.maxRating === null} onClick={() => void choose(null)}>
          No limit
        </button>
      </div>
      {error && <p className="error">{error}</p>}
    </div>
  );
}
