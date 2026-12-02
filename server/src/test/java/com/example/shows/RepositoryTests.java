package com.example.shows;

import com.example.shows.catalog.MaturityRating;
import com.example.shows.catalog.Show;
import com.example.shows.catalog.ShowRepository;
import com.example.shows.household.AccountRepository;
import com.example.shows.household.Profile;
import com.example.shows.household.ProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks the entities and repositories against the dev seed data.
 *
 * This runs against the Compose Postgres with the `dev` profile (both come from
 * compose.yml's environment), so it reads the real seeded rows.
 *
 * @Transactional: each test runs inside a transaction, so lazy relationships
 * (like profile.getHiddenShows()) can load, and anything a test writes is
 * rolled back afterwards.
 */
@SpringBootTest
@Transactional
class RepositoryTests {

    @Autowired ShowRepository shows;
    @Autowired ProfileRepository profiles;
    @Autowired AccountRepository accounts;

    @Test
    void seedHas26Shows() {
        assertThat(shows.count()).isEqualTo(26);
    }

    @Test
    void ratingFilterIncludesLowerRatings() {
        // TV_PG and below: 4 TV_Y + 4 TV_Y7 + 3 TV_G + 4 TV_PG
        assertThat(shows.findByRatingInOrderByTitleAsc(MaturityRating.TV_PG.andBelow())).hasSize(15);
    }

    @Test
    void titleSearchIsCaseInsensitiveAndKeepsAccents() {
        assertThat(shows.findByTitleContainingIgnoreCaseOrderByTitleAsc("pok"))
                .extracting(Show::getTitle)
                .containsExactly("Pokémon");
    }

    @Test
    void riveraHouseholdHasFiveProfiles() {
        var rivera = accounts.findByName("Rivera Household").orElseThrow();
        assertThat(profiles.findByAccountIdOrderByIdAsc(rivera.getId()))
                .extracting(Profile::getDisplayName)
                .containsExactly("Maria", "Daniel", "Sofia", "Leo", "Mia");
    }

    @Test
    void leoSeesOnlyAllowedAndUnhiddenShows() {
        Profile leo = profiles.findByAccount_NameAndDisplayName("Rivera Household", "Leo").orElseThrow();

        assertThat(leo.getMaxRating()).isEqualTo(MaturityRating.TV_Y7);
        assertThat(leo.getHiddenShows()).extracting(Show::getTitle).containsExactly("Pokémon");

        // TV_Y (4) + TV_Y7 (4) = 8, minus hidden Pokémon = 7
        var visible = shows.findVisibleTo(leo.getId(), leo.allowedRatings());
        assertThat(visible).hasSize(7);
        assertThat(visible).extracting(Show::getTitle).doesNotContain("Pokémon", "Stranger Things");
    }

    @Test
    void adultsHaveNoLimit() {
        Profile maria = profiles.findByAccount_NameAndDisplayName("Rivera Household", "Maria").orElseThrow();
        assertThat(maria.isAdult()).isTrue();
        assertThat(shows.findVisibleTo(maria.getId(), maria.allowedRatings())).hasSize(26);
    }
}
