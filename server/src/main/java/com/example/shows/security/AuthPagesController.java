package com.example.shows.security;

import org.springframework.http.MediaType;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import static org.springframework.web.util.HtmlUtils.htmlEscape;

/**
 * The sign-in and sign-out pages, styled like the web app. Self-contained HTML built from
 * Java text blocks: two small pages don't need a template engine.
 *
 * Spring Security still does the real work: POST /login checks the password, POST /logout
 * ends the session, and both require the CSRF token. Spring passes the current token into
 * these methods, and each form carries it in a hidden field.
 *
 * Every value put into the HTML goes through htmlEscape(), so nothing inserted here can
 * ever be interpreted as markup (the XSS rule for string-built HTML).
 */
@Controller
public class AuthPagesController {

    /** ?error after a failed login, ?logout after signing out (both added by Spring Security). */
    @GetMapping(value = "/login", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public String login(CsrfToken csrf,
                        @RequestParam(required = false) String error,
                        @RequestParam(required = false) String logout) {
        String message = "";
        if (error != null) {
            message = "<p class=\"message error\">Wrong email or password.</p>";
        } else if (logout != null) {
            message = "<p class=\"message\">You've been signed out.</p>";
        }

        return page("Sign in", """
                <h1>Shows DGS</h1>
                <p class="muted">Sign in to your household</p>
                %s
                <form method="post" action="/login">
                  %s
                  <label>Email <input type="email" name="username" autocomplete="username" required autofocus></label>
                  <label>Password <input type="password" name="password" autocomplete="current-password" required></label>
                  <button type="submit">Sign in</button>
                </form>
                <p class="muted small">
                  Demo: <code>rivera@example.com</code> / <code>rivera-demo</code>
                  &middot; <code>chen@example.com</code> / <code>chen-demo</code>
                </p>
                """.formatted(message, csrfField(csrf)));
    }

    /** "Sign out?" confirmation. Signing out is a POST, so it needs a form (and the token). */
    @GetMapping(value = "/logout", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public String logout(CsrfToken csrf) {
        return page("Sign out", """
                <h1>Sign out?</h1>
                <p class="muted">You'll need to sign in again to keep watching.</p>
                <form method="post" action="/logout">
                  %s
                  <button type="submit">Sign out</button>
                </form>
                <a class="link" href="/">Cancel</a>
                """.formatted(csrfField(csrf)));
    }

    private static String csrfField(CsrfToken csrf) {
        return "<input type=\"hidden\" name=\"%s\" value=\"%s\">"
                .formatted(htmlEscape(csrf.getParameterName()), htmlEscape(csrf.getToken()));
    }

    /** Shared page shell. Colors and fonts: keep in sync with web/src/styles.css. */
    private static String page(String title, String body) {
        return """
                <!doctype html>
                <html lang="en">
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1">
                  <title>%s · Shows DGS</title>
                  <style>
                    :root { color-scheme: dark; --bg: #0f1115; --panel: #171a21; --text: #eef0f4;
                            --muted: #9aa3b2; --accent: #2bb3a3; --danger: #ff6b6b; }
                    * { box-sizing: border-box; }
                    body { margin: 0; min-height: 100vh; display: flex; align-items: center; justify-content: center;
                           background: var(--bg); color: var(--text);
                           font-family: system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif; }
                    main { width: min(24rem, 90vw); display: flex; flex-direction: column; gap: 1rem; text-align: center; }
                    h1 { margin: 0; font-size: 2.2rem; }
                    p { margin: 0; }
                    form { display: flex; flex-direction: column; gap: 0.9rem; text-align: left;
                           background: var(--panel); padding: 1.5rem; border-radius: 10px; }
                    label { display: flex; flex-direction: column; gap: 0.35rem; color: var(--muted); font-size: 0.9rem; }
                    input { font: inherit; padding: 0.6rem; border-radius: 6px; border: 1px solid #333a48;
                            background: var(--bg); color: var(--text); }
                    input:focus { outline: 2px solid var(--accent); border-color: transparent; }
                    button { font: inherit; font-weight: 600; background: var(--accent); color: #06201d; border: 0;
                             border-radius: 6px; padding: 0.65rem; cursor: pointer; }
                    code { background: #232733; padding: 0.1em 0.35em; border-radius: 4px; }
                    .muted { color: var(--muted); }
                    .small { font-size: 0.85rem; line-height: 1.6; }
                    .message { padding: 0.6rem; border-radius: 6px; background: #1d2a2a; }
                    .message.error { background: #2a1d1f; color: var(--danger); }
                    .link { color: var(--muted); }
                  </style>
                </head>
                <body>
                <main>
                %s
                </main>
                </body>
                </html>
                """.formatted(htmlEscape(title), body);
    }
}
