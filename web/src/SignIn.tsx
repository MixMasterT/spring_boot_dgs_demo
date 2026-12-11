/**
 * Login itself is Spring Security's form at /login (proxied to the API). After signing
 * in, Spring redirects back to "/", which is this app.
 */
export function SignIn() {
  return (
    <main className="signin">
      <h1>Shows DGS</h1>
      <p className="muted">A server-driven UI demo built on Netflix DGS.</p>
      <a className="button" href="/login">
        Sign in
      </a>
      <p className="muted small">
        Demo logins: <code>rivera@example.com</code> / <code>rivera-demo</code> (adult PINs 1111, 2222) ·{' '}
        <code>chen@example.com</code> / <code>chen-demo</code> (PIN 3333)
      </p>
    </main>
  );
}
