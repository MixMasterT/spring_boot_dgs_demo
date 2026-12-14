import { useCallback, useEffect, useState } from 'react';

/**
 * A deliberately tiny GraphQL client: one fetch per operation, no cache.
 * Every request is a JSON POST to /graphql on the same origin, so the browser sends the
 * session cookie automatically, and no CSRF token is needed (see the server's SecurityConfig).
 */

/** The API answered 401: there's no logged-in session. */
export class NotLoggedInError extends Error {
  constructor() {
    super('Not logged in');
  }
}

/**
 * The API couldn't be reached: the network failed, or the proxy (Vite or nginx) answered
 * with a 5xx, e.g. because the API is down or still starting.
 */
export class ApiUnavailableError extends Error {
  constructor() {
    super('The API is not reachable');
  }
}

/** The request worked, but GraphQL reported errors (e.g. "Incorrect PIN"). */
export class GraphQLRequestError extends Error {}

export type Variables = Record<string, unknown>;

export async function gql<T>(query: string, variables: Variables = {}): Promise<T> {
  let response: Response;
  try {
    response = await fetch('/graphql', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      credentials: 'same-origin',
      body: JSON.stringify({ query, variables }),
    });
  } catch {
    throw new ApiUnavailableError(); // no response at all (network down, server gone)
  }

  if (response.status === 401) throw new NotLoggedInError();
  if (response.status >= 500) throw new ApiUnavailableError();
  if (!response.ok) throw new Error(`HTTP ${response.status}`);

  // GraphQL errors arrive with HTTP 200, inside the body.
  const body = (await response.json()) as { data?: T; errors?: { message: string }[] };
  if (body.errors?.length) {
    throw new GraphQLRequestError(body.errors.map((e) => e.message).join('; '));
  }
  return body.data as T;
}

interface QueryState<T> {
  data?: T;
  error?: Error;
  loading: boolean;
}

/** Run a query when the component mounts (and when the variables change). refetch() reruns it. */
export function useQuery<T>(query: string, variables: Variables = {}) {
  const [state, setState] = useState<QueryState<T>>({ loading: true });
  const variablesKey = JSON.stringify(variables); // stable dependency for the effect

  const refetch = useCallback(async () => {
    setState((previous) => ({ ...previous, loading: true })); // keep showing old data meanwhile
    try {
      const data = await gql<T>(query, JSON.parse(variablesKey) as Variables);
      setState({ data, loading: false });
    } catch (error) {
      setState({ error: error as Error, loading: false });
    }
  }, [query, variablesKey]);

  useEffect(() => {
    void refetch();
  }, [refetch]);

  return { ...state, refetch };
}

/** "Incorrect PIN" from a GraphQL error; a generic message for anything unexpected. */
export function messageOf(error: unknown): string {
  if (error instanceof GraphQLRequestError) return error.message;
  if (error instanceof ApiUnavailableError) return 'The service is unavailable. Please try again later.';
  return 'Something went wrong. Please try again.';
}
