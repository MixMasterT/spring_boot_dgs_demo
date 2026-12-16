/**
 * Runs once before the tests: wait until the API answers through the proxy.
 * The web container is ready long before the API, which would otherwise fail the first test.
 * A 401 means "up, but not logged in", which is exactly what we're waiting for.
 */
export default async function globalSetup() {
  const baseURL = process.env.BASE_URL ?? 'http://localhost:8000';
  const deadline = Date.now() + 3 * 60_000;

  while (Date.now() < deadline) {
    try {
      const response = await fetch(`${baseURL}/graphql`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ query: '{ __typename }' }),
      });
      if (response.status === 401 || response.ok) return;
    } catch {
      // not reachable yet
    }
    await new Promise((resolve) => setTimeout(resolve, 2_000));
  }
  throw new Error(`The API at ${baseURL} wasn't ready after 3 minutes`);
}
