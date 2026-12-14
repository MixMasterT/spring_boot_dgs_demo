package com.example.shows.security;

import com.example.shows.household.AccountRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

/**
 * Who may call what, and how they log in.
 *
 * Login: Spring Security's form login at /login (it also generates the login page).
 * Success creates a server-side session; the browser holds only the session cookie.
 */
@Configuration
@EnableMethodSecurity // turns on @PreAuthorize (method-level rules, e.g. in ParentalControlsService)
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        // The GraphiQL page itself is public; its queries to /graphql are not.
                        // GET /logout is AuthPagesController's "Sign out?" page.
                        .requestMatchers("/graphiql", "/graphiql/**", "/error", "/logout").permitAll()
                        .anyRequest().authenticated())

                // loginPage("/login"): the page is ours (AuthPagesController), styled like the
                // app; Spring still handles POST /login, CSRF included.
                // After logging in, ALWAYS go to "/" on whatever host the browser is using:
                // through the web app that's the React app; directly on :8080 RootController
                // forwards it to GraphiQL.
                .formLogin(form -> form.loginPage("/login").defaultSuccessUrl("/", true).permitAll())
                .logout(Customizer.withDefaults())

                // CSRF: ON for /login and /logout (AuthPagesController's forms include the token).
                // OFF for /graphql, which is protected instead by:
                //  1. a SameSite=Strict session cookie: browsers don't attach it to requests
                //     that start on another site (application.properties), and
                //  2. /graphql accepting only JSON bodies, which another site can't send
                //     cross-origin without a CORS preflight we never approve.

                .csrf(csrf -> csrf.ignoringRequestMatchers("/graphql"))

                // An API client that isn't logged in gets a plain 401, not a redirect to an HTML page.
                .exceptionHandling(ex -> ex.defaultAuthenticationEntryPointFor(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                        request -> "/graphql".equals(request.getRequestURI())));

        return http.build();
    }

    /**
     * Understands the "{bcrypt}..." prefix on stored hashes, and can verify older
     * algorithms if we ever switch, without breaking existing passwords.
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /**
     * How Spring Security finds a user at login: by email, case-insensitively.
     * Spring then checks the submitted password against the hash with the PasswordEncoder.
     */
    @Bean
    UserDetailsService userDetailsService(AccountRepository accounts) {
        return email -> accounts.findByEmailIgnoreCase(email)
                .filter(account -> account.passwordHashForAuthentication() != null)
                .map(account -> User.withUsername(account.getEmail())
                        .password(account.passwordHashForAuthentication())
                        .roles("HOUSEHOLD")
                        .build())
                // Same message for "no such email" and "no password": don't reveal which emails exist.
                .orElseThrow(() -> new UsernameNotFoundException("Bad credentials"));
    }
}
