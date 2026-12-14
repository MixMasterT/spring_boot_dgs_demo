package com.example.shows;

import com.example.shows.household.ProfileRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end over real HTTP: a real server on a random port, a real login form,
 * real session cookies. This test class goes through Spring Security's filter
 * chain and CurrentViewer's session handling; every other test calls DGS directly.
 * 
 * The client is the JDK's own HttpClient with a CookieManager, which behaves like a
 * minimal browser: it stores cookies from responses and sends them back.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class HttpSecurityTests {

    private static final Pattern CSRF_INPUT = Pattern.compile("<input[^>]*name=\"_csrf\"[^>]*>");
    private static final Pattern VALUE_ATTR = Pattern.compile("value=\"([^\"]+)\"");

    @Value("${local.server.port}") int port;
    @Autowired ProfileRepository profiles;

    private CookieManager cookies;
    private HttpClient browser;

    @BeforeEach
    void freshBrowser() {
        cookies = new CookieManager();
        browser = HttpClient.newBuilder()
                .cookieHandler(cookies)
                .followRedirects(HttpClient.Redirect.NEVER) // so we can assert on the redirects themselves
                .build();
    }

    // ------------------------------------------------------------ helpers

    private URI url(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static String form(String... keysAndValues) {
        var sb = new StringBuilder();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            if (!sb.isEmpty()) sb.append('&');
            sb.append(URLEncoder.encode(keysAndValues[i], StandardCharsets.UTF_8)).append('=')
              .append(URLEncoder.encode(keysAndValues[i + 1], StandardCharsets.UTF_8));
        }
        return sb.toString();
    }

    /** Log in the way a person does: load the login page, then submit its form (with its CSRF token). */
    private HttpResponse<String> login(String email, String password) throws Exception {
        String page = browser.send(HttpRequest.newBuilder(url("/login")).GET().build(),
                HttpResponse.BodyHandlers.ofString()).body();

        Matcher input = CSRF_INPUT.matcher(page);
        assertThat(input.find()).as("login page contains a CSRF token").isTrue();
        Matcher value = VALUE_ATTR.matcher(input.group());
        assertThat(value.find()).isTrue();

        return browser.send(HttpRequest.newBuilder(url("/login"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(
                                form("username", email, "password", password, "_csrf", value.group(1))))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    /** POST a GraphQL query as JSON. Note: no CSRF token (see SecurityConfig for why that's safe). */
    private HttpResponse<String> graphql(String query) throws Exception {
        String json = "{\"query\":\"" + query.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}";
        return browser.send(HttpRequest.newBuilder(url("/graphql"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private String profileId(String household, String name) {
        return profiles.findByAccount_NameAndDisplayName(household, name).orElseThrow().getId().toString();
    }

    private String sessionId() {
        return cookies.getCookieStore().getCookies().stream()
                .filter(c -> c.getName().equals("JSESSIONID"))
                .map(HttpCookie::getValue)
                .findFirst().orElse(null);
    }

    private static List<String> componentTypes(String body) {
        return JsonPath.read(body, "$.data.screen.components[*].__typename");
    }

    // ------------------------------------------------------------ not logged in

    @Test
    void graphqlWithoutLoginIs401NotARedirect() throws Exception {
        assertThat(graphql("{ shows { title } }").statusCode()).isEqualTo(401);
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        HttpResponse<String> response = login("rivera@example.com", "not-the-password");

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location")).hasValueSatisfying(
                location -> assertThat(location).contains("/login?error"));
        assertThat(graphql("{ shows { title } }").statusCode()).isEqualTo(401);
    }

    // ------------------------------------------------------------ logged in

    @Test
    void loginRedirectsHomeAndOpensTheApi() throws Exception {
        HttpResponse<String> response = login("rivera@example.com", "rivera-demo");

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location")).hasValueSatisfying(
                location -> assertThat(URI.create(location).getPath()).isEqualTo("/")); // relative or absolute

        String household = JsonPath.read(graphql("{ viewer { household { name } } }").body(),
                "$.data.viewer.household.name");
        assertThat(household).isEqualTo("Rivera Household");
    }

    @Test
    void childSessionEndToEnd() throws Exception {
        login("rivera@example.com", "rivera-demo");
        graphql("mutation { selectProfile(profileId: \"" + profileId("Rivera Household", "Leo") + "\") { displayName } }");

        // The session remembers Leo: the screen has no controls...
        assertThat(componentTypes(graphql("{ screen(name: \"home\") { components { __typename } } }").body()))
                .doesNotContain("RatingLimitSelector", "ShowVisibilityList");

        // ...and Leo can't raise his own limit, even by sending the mutation directly.
        String body = graphql("mutation { setMaxRating(profileId: \"" + profileId("Rivera Household", "Leo")
                + "\", rating: TV_MA) { maxRating } }").body();
        List<String> errors = JsonPath.read(body, "$.errors[*].message");
        assertThat(errors).anySatisfy(message -> assertThat(message).containsIgnoringCase("denied"));
    }

    @Test
    void adultProfileNeedsItsPin() throws Exception {
        login("rivera@example.com", "rivera-demo");
        String maria = profileId("Rivera Household", "Maria");

        String noPin = graphql("mutation { selectProfile(profileId: \"" + maria + "\") { displayName } }").body();
        assertThat(JsonPath.<List<String>>read(noPin, "$.errors[*].message"))
                .anySatisfy(message -> assertThat(message).contains("Incorrect PIN"));

        graphql("mutation { selectProfile(profileId: \"" + maria + "\", pin: \"1111\") { displayName } }");
        assertThat(componentTypes(graphql("{ screen(name: \"home\") { components { __typename } } }").body()))
                .contains("RatingLimitSelector", "ShowVisibilityList");
    }

    @Test
    void selectingAProfileIssuesANewSessionId() throws Exception {
        login("rivera@example.com", "rivera-demo");
        String before = sessionId();

        graphql("mutation { selectProfile(profileId: \"" + profileId("Rivera Household", "Maria")
                + "\", pin: \"1111\") { displayName } }");

        assertThat(sessionId()).isNotNull().isNotEqualTo(before); // session fixation defense
    }

    @Test
    void cannotSelectAnotherHouseholdsProfile() throws Exception {
        login("chen@example.com", "chen-demo");

        String body = graphql("mutation { selectProfile(profileId: \""
                + profileId("Rivera Household", "Leo") + "\") { displayName } }").body();

        assertThat(JsonPath.<List<String>>read(body, "$.errors[*].message"))
                .anySatisfy(message -> assertThat(message).contains("not found"));
    }

    // ------------------------------------------------------------ our login and logout pages

    @Test
    void loginPageIsTheAppsOwnAndCarriesACsrfToken() throws Exception {
        String page = browser.send(HttpRequest.newBuilder(url("/login")).GET().build(),
                HttpResponse.BodyHandlers.ofString()).body();

        assertThat(page).contains("Shows DGS", "Sign in to your household");
        assertThat(CSRF_INPUT.matcher(page).find()).isTrue();
    }

    @Test
    void failedLoginShowsAMessage() throws Exception {
        login("rivera@example.com", "not-the-password");

        String page = browser.send(HttpRequest.newBuilder(url("/login?error")).GET().build(),
                HttpResponse.BodyHandlers.ofString()).body();
        assertThat(page).contains("Wrong email or password.");
    }

    @Test
    void loginWithoutTheCsrfTokenIsRejected() throws Exception {
        // Correct password, but no _csrf field: CSRF protection on /login is still on.
        HttpResponse<String> response = browser.send(HttpRequest.newBuilder(url("/login"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(
                                form("username", "rivera@example.com", "password", "rivera-demo")))
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(graphql("{ viewer { household { name } } }").statusCode()).isEqualTo(401);
    }

    @Test
    void signingOutThroughTheLogoutPageEndsTheSession() throws Exception {
        login("rivera@example.com", "rivera-demo");
        assertThat(graphql("{ viewer { household { name } } }").statusCode()).isEqualTo(200);

        // The "Sign out?" page carries its own CSRF token; submit its form.
        String page = browser.send(HttpRequest.newBuilder(url("/logout")).GET().build(),
                HttpResponse.BodyHandlers.ofString()).body();
        Matcher input = CSRF_INPUT.matcher(page);
        assertThat(input.find()).isTrue();
        Matcher value = VALUE_ATTR.matcher(input.group());
        assertThat(value.find()).isTrue();

        HttpResponse<String> response = browser.send(HttpRequest.newBuilder(url("/logout"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(form("_csrf", value.group(1))))
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location")).hasValueSatisfying(
                location -> assertThat(location).contains("/login?logout"));
        assertThat(graphql("{ viewer { household { name } } }").statusCode()).isEqualTo(401);
    }
}
