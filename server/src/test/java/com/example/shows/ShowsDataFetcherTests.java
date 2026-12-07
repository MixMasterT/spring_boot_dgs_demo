package com.example.shows;

import com.example.shows.household.ProfileRepository;
import com.example.shows.security.CurrentViewer;
import com.example.shows.security.ViewerContext;
import com.netflix.graphql.dgs.DgsQueryExecutor;
import graphql.ExecutionResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Runs real GraphQL queries through DGS (no HTTP), against the seeded dev database.
 * Logged in as Maria (adult, no limit) unless a test says otherwise.
 */
@SpringBootTest
class ShowsDataFetcherTests {

    @Autowired DgsQueryExecutor dgsQueryExecutor;
    @Autowired ProfileRepository profiles;
    @MockitoBean CurrentViewer currentViewer;

    @BeforeEach
    void loggedInAsMaria() {
        TestViewers.actAs(currentViewer, profiles, "Rivera Household", "Maria");
    }

    private List<String> titles(String query) {
        return dgsQueryExecutor.executeAndExtractJsonPath(query, "data.shows[*].title");
    }

    @Test
    void showsComesFromTheDatabase() {
        List<String> titles = dgsQueryExecutor.executeAndExtractJsonPath(
                "{ shows { title releaseYear } }",
                "data.shows[*].title");

        assertThat(titles).hasSize(26).contains("Bluey", "Stranger Things", "Pokémon");
    }

    @Test
    void titleFilterIsCaseInsensitive() {
        List<String> titles = dgsQueryExecutor.executeAndExtractJsonPath(
                "{ shows(titleFilter: \"the\") { title } }",
                "data.shows[*].title");

        // Alphabetical, matching "the" anywhere in the title
        assertThat(titles).containsExactly(
                "Avatar: The Last Airbender",
                "Kung Fu Panda: The Paws of Destiny",
                "Orange Is the New Black",
                "The Crown",
                "The Great British Baking Show",
                "The Office");
    }

    @Test
    void maxRatingIncludesLowerRatings() {
        List<String> ratings = dgsQueryExecutor.executeAndExtractJsonPath(
                "{ shows(maxRating: TV_Y7) { title rating } }",
                "data.shows[*].rating");

        // 4 TV_Y + 4 TV_Y7
        assertThat(ratings).hasSize(8).containsOnly("TV_Y", "TV_Y7");
    }

    // ------------------------------------------------------------ children's catalog

    @Test
    void childSeesOnlyAllowedRatingsMinusHiddenShows() {
        TestViewers.actAs(currentViewer, profiles, "Rivera Household", "Leo"); // TV_Y7, Pokémon hidden

        List<String> titles = titles("{ shows { title } }");

        // TV_Y (4) + TV_Y7 (4) = 8, minus hidden Pokémon = 7
        assertThat(titles).hasSize(7).doesNotContain("Pokémon", "Stranger Things", "Ozark");
    }

    @Test
    void childCannotWidenTheirLimitWithMaxRating() {
        TestViewers.actAs(currentViewer, profiles, "Rivera Household", "Leo");

        assertThat(titles("{ shows(maxRating: TV_MA) { title } }")).hasSize(7);
    }

    @Test
    void childCanNarrowTheirLimitWithMaxRating() {
        TestViewers.actAs(currentViewer, profiles, "Rivera Household", "Leo");

        assertThat(titles("{ shows(maxRating: TV_Y) { title } }"))
                .containsExactly("Bluey", "Octonauts", "Peppa Pig", "Puffin Rock");
    }

    @Test
    void titleFilterCombinesWithAChildsLimit() {
        TestViewers.actAs(currentViewer, profiles, "Rivera Household", "Sofia"); // TV_PG

        assertThat(titles("{ shows(titleFilter: \"the\") { title } }")).containsExactly(
                "Avatar: The Last Airbender",          // TV_Y7
                "Kung Fu Panda: The Paws of Destiny",  // TV_Y7
                "The Great British Baking Show");      // TV_PG; The Crown/The Office are too mature
    }

    @Test
    void noProfileSelectedMeansNoCatalog() {
        long riveraAccount = profiles.findByAccount_NameAndDisplayName("Rivera Household", "Maria")
                .orElseThrow().getAccount().getId();
        when(currentViewer.require()).thenReturn(new ViewerContext(riveraAccount, null, null));

        ExecutionResult result = dgsQueryExecutor.execute("{ shows { title } }");

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getMessage()).contains("Select a profile first");
    }
}
