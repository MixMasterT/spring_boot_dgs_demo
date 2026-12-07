package com.example.shows.security;

import com.example.shows.household.AccountRepository;
import com.example.shows.household.Profile;
import com.example.shows.household.ProfileRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Optional;

/**
 * Builds the {@link ViewerContext} for the current request from two places:
 *  - the SecurityContext, which Spring Security fills from the session on every
 *    request: WHO logged in (the household's email), and
 *  - an attribute in the HTTP session: WHICH profile they picked.
 *
 * This is the one class that knows about sessions; everything else just asks for a ViewerContext.
 */
@Component
public class CurrentViewer {

    private static final String ACTIVE_PROFILE_ID = "activeProfileId";

    private final AccountRepository accounts;
    private final ProfileRepository profiles;

    public CurrentViewer(AccountRepository accounts, ProfileRepository profiles) {
        this.accounts = accounts;
        this.profiles = profiles;
    }

    /** The viewer, or empty if nobody is logged in. */
    public Optional<ViewerContext> get() {
        return loggedInEmail()
                .flatMap(accounts::findByEmailIgnoreCase)
                .map(account -> activeProfile(account.getId())
                        .map(p -> new ViewerContext(account.getId(), p.getId(), p.getProfileType()))
                        .orElseGet(() -> new ViewerContext(account.getId(), null, null)));
    }

    /**
     * True only if someone is logged in AND their active profile is an adult.
     * Used in @PreAuthorize expressions as "@currentViewer.isAdult()".
     */
    public boolean isAdult() {
        return get().map(ViewerContext::isAdult).orElse(false);
    }

    /** The viewer, or a PERMISSION_DENIED GraphQL error if nobody is logged in. */
    public ViewerContext require() {
        return get().orElseThrow(() -> new AccessDeniedException("Login required"));
    }

    /**
     * Remember the chosen profile in the session.
     *
     * changeSessionId(): switching to a more powerful profile (e.g. a child's to a
     * parent's) is a privilege change, so issue a new session id. That defeats
     * "session fixation", where an attacker plants a session id they already know.
     */
    public void activate(Profile profile) {
        HttpServletRequest request = currentRequest()
                .orElseThrow(() -> new IllegalStateException("Selecting a profile needs an HTTP request"));
        request.changeSessionId();
        request.getSession().setAttribute(ACTIVE_PROFILE_ID, profile.getId());
    }

    private Optional<String> loggedInEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        return Optional.of(auth.getName());
    }

    /** The session's active profile, but only if it still belongs to this account. */
    private Optional<Profile> activeProfile(long accountId) {
        return currentRequest()
                .map(request -> request.getSession(false))
                .map(session -> (Long) session.getAttribute(ACTIVE_PROFILE_ID))
                .flatMap(profiles::findById)
                .filter(profile -> profile.getAccount().getId() == accountId);
    }

    /** The HTTP request being handled on this thread, if any (tests calling DGS directly have none). */
    private static Optional<HttpServletRequest> currentRequest() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs
                ? Optional.of(attrs.getRequest())
                : Optional.empty();
    }
}
