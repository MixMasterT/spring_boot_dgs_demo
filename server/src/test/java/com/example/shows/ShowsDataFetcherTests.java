package com.example.shows;

import com.netflix.graphql.dgs.DgsQueryExecutor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs real GraphQL queries through DGS (no HTTP), against the seeded dev database.
 */
@SpringBootTest
class ShowsDataFetcherTests {

    @Autowired
    DgsQueryExecutor dgsQueryExecutor;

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
}
