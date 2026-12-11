import { useState } from 'react';
import { gql, messageOf } from '../api';
import { HIDE_SHOW, ratingLabel, UNHIDE_SHOW, type ShowVisibilityListComponent } from '../graphql';
import type { ComponentProps } from './registry';

/** Parent-only. One switch per show within the child's limit. */
export function ShowVisibilityList({ component, onChange }: ComponentProps<ShowVisibilityListComponent>) {
  const { profile, shows } = component;
  const [busyShowId, setBusyShowId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function toggle(showId: string, hidden: boolean) {
    setBusyShowId(showId);
    setError(null);
    try {
      await gql(hidden ? UNHIDE_SHOW : HIDE_SHOW, { profileId: profile.id, showId });
      onChange();
    } catch (e) {
      setError(messageOf(e));
    } finally {
      setBusyShowId(null);
    }
  }

  return (
    <div className="control">
      <span className="control-label">Shows {profile.displayName} can see</span>
      <ul className="visibility-list">
        {shows.map(({ show, hidden }) => (
          <li key={show.id} className={hidden ? 'is-hidden' : undefined}>
            <label>
              <input
                type="checkbox"
                checked={!hidden}
                disabled={busyShowId === show.id}
                onChange={() => void toggle(show.id, hidden)}
              />
              <span className="badge">{ratingLabel(show.rating)}</span>
              {show.title}
            </label>
          </li>
        ))}
      </ul>
      {error && <p className="error">{error}</p>}
    </div>
  );
}
