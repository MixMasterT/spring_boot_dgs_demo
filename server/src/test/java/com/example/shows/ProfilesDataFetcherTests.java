package com.example.shows;

import com.netflix.graphql.dgs.DgsQueryExecutor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ProfilesDataFetcherTests {

    @Autowired
    DgsQueryExecutor dgsQueryExecutor;

    @Test
    void profilesAreListedInCreationOrder() {
        List<String> names = dgsQueryExecutor.executeAndExtractJsonPath(
                "{ profiles { displayName } }",
                "data.profiles[*].displayName");

        assertThat(names).containsExactly("Maria", "Daniel", "Sofia", "Leo", "Mia", "Wei", "Lily");
    }

    @Test
    void hiddenShowsResolvePerProfile() {
        // JsonPath filter: the hidden show titles of the profile named Leo
        List<String> leosHidden = dgsQueryExecutor.executeAndExtractJsonPath(
                "{ profiles { displayName hiddenShows { title } } }",
                "data.profiles[?(@.displayName == 'Leo')].hiddenShows[*].title");

        assertThat(leosHidden).containsExactly("Pokémon");
    }

    @Test
    void adultsHaveNoMaxRating() {
        List<Object> mariasLimit = dgsQueryExecutor.executeAndExtractJsonPath(
                "{ profiles { displayName profileType maxRating } }",
                "data.profiles[?(@.displayName == 'Maria')].maxRating");

        assertThat(mariasLimit).containsExactly((Object) null);
    }

    @Test
    void unknownProfileIdReturnsNull() {
        Object profile = dgsQueryExecutor.executeAndExtractJsonPath(
                "{ profile(id: \"999999\") { displayName } }",
                "data.profile");

        assertThat(profile).isNull();
    }
}
