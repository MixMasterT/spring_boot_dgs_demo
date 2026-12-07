package com.example.shows;

import com.example.shows.catalog.ShowRepository;
import com.example.shows.household.ProfileRepository;
import com.example.shows.household.ProfileType;
import com.example.shows.security.CurrentViewer;
import com.example.shows.security.ViewerContext;
import com.netflix.graphql.dgs.DgsQueryExecutor;
import graphql.ExecutionResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

/**
 * Mutations really change the dev database (the service commits its own
 * transaction), so every test puts the data back in a finally block.
 *
 * DgsQueryExecutor skips HTTP, so there's no login or session here. Instead,
 * @MockitoBean swaps the real CurrentViewer for a Mockito mock, and each test says
 * who is calling. By default: Wei, the adult in the Chen household (Lily's parent).
 */
@SpringBootTest
class ParentalControlsMutationTests {

    // Variables ($profileId etc.) keep values out of the query string, like a real client.
    private static final String SET_MAX_RATING = """
            mutation($profileId: ID!, $rating: MaturityRating) {
              setMaxRating(profileId: $profileId, rating: $rating) { displayName maxRating }
            }""";

    private static final String HIDE_SHOW = """
            mutation($profileId: ID!, $showId: ID!) {
              hideShow(profileId: $profileId, showId: $showId) { hiddenShows { title } }
            }""";

    private static final String UNHIDE_SHOW = """
            mutation($profileId: ID!, $showId: ID!) {
              unhideShow(profileId: $profileId, showId: $showId) { hiddenShows { title } }
            }""";

    @Autowired DgsQueryExecutor dgsQueryExecutor;
    @Autowired ProfileRepository profiles;
    @Autowired ShowRepository shows;

    @MockitoBean CurrentViewer currentViewer;

    @BeforeEach
    void loggedInAsWei() {
        actAs("Chen Household", "Wei");
    }

    /** Make the mock CurrentViewer report this profile as the active one. */
    private void actAs(String household, String name) {
        var profile = profiles.findByAccount_NameAndDisplayName(household, name).orElseThrow();
        var viewer = new ViewerContext(profile.getAccount().getId(), profile.getId(), profile.getProfileType());
        reset(currentViewer);
        when(currentViewer.get()).thenReturn(java.util.Optional.of(viewer));
        when(currentViewer.require()).thenReturn(viewer);
        when(currentViewer.isAdult()).thenReturn(profile.getProfileType() == ProfileType.ADULT);
    }

    private String profileId(String household, String name) {
        return profiles.findByAccount_NameAndDisplayName(household, name).orElseThrow().getId().toString();
    }

    private String showId(String title) {
        return shows.findByTitle(title).orElseThrow().getId().toString();
    }

    /** Map.of() doesn't allow null values, and "rating: null" is a meaningful input here. */
    private static Map<String, Object> ratingVars(String profileId, String rating) {
        var vars = new HashMap<String, Object>();
        vars.put("profileId", profileId);
        vars.put("rating", rating);
        return vars;
    }

    @Test
    void setMaxRatingChangesAChildsLimit() {
        String lily = profileId("Chen Household", "Lily"); // seeded at TV_14
        try {
            String newLimit = dgsQueryExecutor.executeAndExtractJsonPath(
                    SET_MAX_RATING, "data.setMaxRating.maxRating", ratingVars(lily, "TV_PG"));
            assertThat(newLimit).isEqualTo("TV_PG");

            // Read it back with a separate query: the change was committed.
            String reread = dgsQueryExecutor.executeAndExtractJsonPath(
                    "query($id: ID!) { profile(id: $id) { maxRating } }",
                    "data.profile.maxRating", Map.of("id", lily));
            assertThat(reread).isEqualTo("TV_PG");
        } finally {
            dgsQueryExecutor.execute(SET_MAX_RATING, ratingVars(lily, "TV_14"));
        }
    }

    @Test
    void nullRatingRemovesTheLimit() {
        String lily = profileId("Chen Household", "Lily");
        try {
            Object limit = dgsQueryExecutor.executeAndExtractJsonPath(
                    SET_MAX_RATING, "data.setMaxRating.maxRating", ratingVars(lily, null));
            assertThat(limit).isNull();
        } finally {
            dgsQueryExecutor.execute(SET_MAX_RATING, ratingVars(lily, "TV_14"));
        }
    }

    @Test
    void hideAndUnhideAShow() {
        Map<String, Object> vars = Map.of(
                "profileId", profileId("Chen Household", "Lily"),
                "showId", showId("Wednesday"));
        try {
            List<String> hidden = dgsQueryExecutor.executeAndExtractJsonPath(
                    HIDE_SHOW, "data.hideShow.hiddenShows[*].title", vars);
            assertThat(hidden).containsExactly("Wednesday");

            // Hiding again is harmless.
            hidden = dgsQueryExecutor.executeAndExtractJsonPath(
                    HIDE_SHOW, "data.hideShow.hiddenShows[*].title", vars);
            assertThat(hidden).containsExactly("Wednesday");

            hidden = dgsQueryExecutor.executeAndExtractJsonPath(
                    UNHIDE_SHOW, "data.unhideShow.hiddenShows[*].title", vars);
            assertThat(hidden).isEmpty();
        } finally {
            dgsQueryExecutor.execute(UNHIDE_SHOW, vars);
        }
    }

    @Test
    void adultProfilesHaveNoParentalControls() {
        // Wei targets himself: his own household, but an adult.
        ExecutionResult result = dgsQueryExecutor.execute(
                SET_MAX_RATING, ratingVars(profileId("Chen Household", "Wei"), "TV_Y"));

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getMessage()).contains("only to child profiles");
        // And nothing changed:
        assertThat(profiles.findByAccount_NameAndDisplayName("Chen Household", "Wei")
                .orElseThrow().getMaxRating()).isNull();
    }

    // ------------------------------------------------------------ household ownership

    @Test
    void adultCannotManageAnotherHouseholdsChild() {
        // Wei (Chen) targets Leo (Rivera): reported as "not found", and Leo is untouched.
        ExecutionResult result = dgsQueryExecutor.execute(
                SET_MAX_RATING, ratingVars(profileId("Rivera Household", "Leo"), "TV_MA"));

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getMessage()).contains("not found");
        assertThat(profiles.findByAccount_NameAndDisplayName("Rivera Household", "Leo")
                .orElseThrow().getMaxRating()).hasToString("TV_Y7");
    }

    @Test
    void anotherHouseholdsAdultAlsoLooksNotFound() {
        // Wei targets Maria (Rivera adult): "not found", NOT "only child profiles",
        // which would reveal that profile exists and is an adult.
        ExecutionResult result = dgsQueryExecutor.execute(
                SET_MAX_RATING, ratingVars(profileId("Rivera Household", "Maria"), "TV_Y"));

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getMessage()).contains("not found");
    }

    @Test
    void cannotHideShowsForAnotherHouseholdsChild() {
        actAs("Rivera Household", "Maria");

        ExecutionResult result = dgsQueryExecutor.execute(HIDE_SHOW, Map.of(
                "profileId", profileId("Chen Household", "Lily"),
                "showId", showId("Wednesday")));

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getMessage()).contains("not found");
    }

    @Test
    void adultCanManageOwnHouseholdsChild() {
        actAs("Rivera Household", "Maria");
        String leo = profileId("Rivera Household", "Leo");
        try {
            String limit = dgsQueryExecutor.executeAndExtractJsonPath(
                    SET_MAX_RATING, "data.setMaxRating.maxRating", ratingVars(leo, "TV_G"));
            assertThat(limit).isEqualTo("TV_G");
        } finally {
            dgsQueryExecutor.execute(SET_MAX_RATING, ratingVars(leo, "TV_Y7"));
        }
    }

    @Test
    void unknownProfileIsReportedAsNotFound() {
        ExecutionResult result = dgsQueryExecutor.execute(SET_MAX_RATING, ratingVars("999999", "TV_Y"));

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getMessage()).contains("not found");
    }

    // ------------------------------------------------------------ @PreAuthorize

    @Test
    void childCannotChangeParentalControls() {
        actAs("Chen Household", "Lily");

        ExecutionResult result = dgsQueryExecutor.execute(
                SET_MAX_RATING, ratingVars(profileId("Chen Household", "Lily"), null));

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getMessage()).containsIgnoringCase("denied");
        // Lily's limit is untouched:
        assertThat(profiles.findByAccount_NameAndDisplayName("Chen Household", "Lily")
                .orElseThrow().getMaxRating()).hasToString("TV_14");
    }

    @Test
    void nobodyLoggedInCannotHideShows() {
        reset(currentViewer); // a bare mock: get() is empty, isAdult() is false

        ExecutionResult result = dgsQueryExecutor.execute(HIDE_SHOW, Map.of(
                "profileId", profileId("Chen Household", "Lily"),
                "showId", showId("Wednesday")));

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getMessage()).containsIgnoringCase("denied");
    }
}
