package com.example.shows;

import com.example.shows.household.ProfileRepository;
import com.example.shows.security.CurrentViewer;
import com.netflix.graphql.dgs.DgsQueryExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Logged in as the Rivera household (Maria active) unless a test says otherwise. */
@SpringBootTest
class ProfilesDataFetcherTests {

    @Autowired DgsQueryExecutor dgsQueryExecutor;
    @Autowired ProfileRepository profiles;
    @MockitoBean CurrentViewer currentViewer;

    @BeforeEach
    void loggedInAsMaria() {
        TestViewers.actAs(currentViewer, profiles, "Rivera Household", "Maria");
    }

    @Test
    void profilesAreListedInCreationOrder() {
        List<String> names = dgsQueryExecutor.executeAndExtractJsonPath(
                "{ profiles { displayName } }",
                "data.profiles[*].displayName");

        assertThat(names).containsExactly("Maria", "Daniel", "Sofia", "Leo", "Mia");
    }

    @Test
    void eachHouseholdSeesOnlyItsOwnProfiles() {
        TestViewers.actAs(currentViewer, profiles, "Chen Household", "Wei");

        List<String> names = dgsQueryExecutor.executeAndExtractJsonPath(
                "{ profiles { displayName } }",
                "data.profiles[*].displayName");

        assertThat(names).containsExactly("Wei", "Lily");
    }

    @Test
    void anotherHouseholdsProfileIdReturnsNull() {
        String lilyId = profiles.findByAccount_NameAndDisplayName("Chen Household", "Lily")
                .orElseThrow().getId().toString();

        Object lily = dgsQueryExecutor.executeAndExtractJsonPath(
                "query($id: ID!) { profile(id: $id) { displayName } }",
                "data.profile",
                java.util.Map.of("id", lilyId));

        assertThat(lily).isNull(); // exists, but not in Maria's household
    }

    @Test
    void ownHouseholdsProfileById() {
        String leoId = profiles.findByAccount_NameAndDisplayName("Rivera Household", "Leo")
                .orElseThrow().getId().toString();

        String name = dgsQueryExecutor.executeAndExtractJsonPath(
                "query($id: ID!) { profile(id: $id) { displayName } }",
                "data.profile.displayName",
                java.util.Map.of("id", leoId));

        assertThat(name).isEqualTo("Leo");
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
