import { useState } from 'react';
import { ApiUnavailableError, messageOf, NotLoggedInError, useQuery } from './api';
import { Avatar } from './Avatar';
import { VIEWER_QUERY, type Viewer } from './graphql';
import { HomeScreen } from './screen/HomeScreen';
import { SignIn } from './SignIn';
import { WhoIsWatching } from './WhoIsWatching';

/**
 * Three states, all decided by asking the server "who am I?":
 *   not logged in -> SignIn
 *   no profile    -> WhoIsWatching
 *   profile       -> HomeScreen (built by the server for that profile)
 */
export default function App() {
  const { data, error, refetch } = useQuery<{ viewer: Viewer }>(VIEWER_QUERY);
  const [switching, setSwitching] = useState(false);

  if (error instanceof NotLoggedInError) return <SignIn />;
  if (error instanceof ApiUnavailableError) {
    return (
      <main className="signin">
        <h1>Shows DGS</h1>
        <p className="muted">The service is unavailable. Please try again later.</p>
        <button className="button" onClick={() => void refetch()}>
          Try again
        </button>
      </main>
    );
  }
  if (error) return <p className="error">{messageOf(error)}</p>;
  if (!data) return <p className="muted">Loading…</p>;

  const { household, activeProfile } = data.viewer;

  if (!activeProfile || switching) {
    return (
      <WhoIsWatching
        household={household}
        onSelected={() => {
          setSwitching(false);
          void refetch();
        }}
        onCancel={activeProfile ? () => setSwitching(false) : undefined}
      />
    );
  }

  return (
    <>
      <nav className="topbar">
        <strong className="brand">Shows DGS</strong>
        <span className="spacer" />
        <button className="who-chip" onClick={() => setSwitching(true)} title="Switch profile">
          <Avatar avatarKey={activeProfile.avatarKey} size={32} />
          {activeProfile.displayName}
        </button>
        <a className="link" href="/logout">
          Sign out
        </a>
      </nav>
      {/* key: a different profile means a fresh HomeScreen and a fresh screen query. */}
      <HomeScreen key={activeProfile.id} />
    </>
  );
}
