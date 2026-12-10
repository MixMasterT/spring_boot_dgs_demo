import { messageOf, useQuery } from '../api';
import { HOME_SCREEN_QUERY, type Screen } from '../graphql';
import { RenderComponent } from './registry';

/**
 * Fetches the "home" screen and draws whatever the server sent, in order.
 * There is no role logic here: a child and a parent run this exact code.
 */
export function HomeScreen() {
  const { data, error, refetch } = useQuery<{ screen: Screen }>(HOME_SCREEN_QUERY);

  if (error) return <p className="error">{messageOf(error)}</p>;
  if (!data) return <p className="muted">Loading…</p>;

  return (
    <main className="screen">
      <h1>{data.screen.title}</h1>
      {data.screen.components.map((component) => (
        <RenderComponent key={component.id} component={component} onChange={() => void refetch()} />
      ))}
    </main>
  );
}
