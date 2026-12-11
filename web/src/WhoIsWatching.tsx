import { useState, type FormEvent } from 'react';
import { gql, messageOf } from './api';
import { SELECT_PROFILE, type Profile, type Viewer } from './graphql';
import { Avatar } from './Avatar';

interface Props {
  household: Viewer['household'];
  onSelected: () => void;
  onCancel?: () => void;
}

/** "Who's watching?": pick a profile; PIN-protected (adult) profiles ask for their PIN. */
export function WhoIsWatching({ household, onSelected, onCancel }: Props) {
  const [pinFor, setPinFor] = useState<Profile | null>(null);
  const [pin, setPin] = useState('');
  const [error, setError] = useState<string | null>(null);

  async function select(profile: Profile, pinValue: string | null) {
    setError(null);
    try {
      // The server checks the PIN and the household, and stores the choice in the session.
      await gql(SELECT_PROFILE, { profileId: profile.id, pin: pinValue });
      onSelected();
    } catch (e) {
      setError(messageOf(e));
    }
  }

  function choose(profile: Profile) {
    if (profile.pinProtected) {
      setPinFor(profile);
      setPin('');
      setError(null);
    } else {
      void select(profile, null);
    }
  }

  function submitPin(event: FormEvent) {
    event.preventDefault();
    if (pinFor) void select(pinFor, pin);
  }

  return (
    <main className="who">
      <h1>Who's watching?</h1>
      <p className="muted">{household.name}</p>

      <ul className="profiles">
        {household.profiles.map((profile) => (
          <li key={profile.id}>
            <button className="profile" onClick={() => choose(profile)}>
              <Avatar avatarKey={profile.avatarKey} />
              <span>{profile.displayName}</span>
              {profile.pinProtected && <span className="lock" aria-label="PIN protected">🔒</span>}
            </button>
          </li>
        ))}
      </ul>

      {pinFor && (
        <form className="pin" onSubmit={submitPin}>
          <label>
            PIN for {pinFor.displayName}
            <input
              type="password"
              inputMode="numeric"
              autoFocus
              value={pin}
              onChange={(e) => setPin(e.target.value)}
            />
          </label>
          <button type="submit">Continue</button>
        </form>
      )}

      {error && <p className="error">{error}</p>}
      {onCancel && (
        <button className="link" onClick={onCancel}>
          Back
        </button>
      )}
    </main>
  );
}
