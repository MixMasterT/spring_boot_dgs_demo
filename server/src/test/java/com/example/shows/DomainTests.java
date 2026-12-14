package com.example.shows;

import com.example.shows.catalog.MaturityRating;
import com.example.shows.catalog.Show;
import com.example.shows.household.Account;
import com.example.shows.household.Profile;
import com.example.shows.household.ProfileType;
import org.junit.jupiter.api.Test;

import static com.example.shows.catalog.MaturityRating.TV_G;
import static com.example.shows.catalog.MaturityRating.TV_MA;
import static com.example.shows.catalog.MaturityRating.TV_PG;
import static com.example.shows.catalog.MaturityRating.TV_Y;
import static com.example.shows.catalog.MaturityRating.TV_Y7;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Plain unit tests: no Spring, no database, no annotations beyond @Test. They run in
 * milliseconds and pin down the domain rules everything else builds on.
 * (Note: no @SpringBootTest. Objects are created with `new`.)
 */
class DomainTests {

    private final Account household = new Account("Test Household");

    private Profile child(MaturityRating limit) {
        return new Profile(household, "Kid", ProfileType.CHILD, limit, "default");
    }

    private Profile adult() {
        return new Profile(household, "Parent", ProfileType.ADULT, null, "default");
    }

    // ------------------------------------------------------------ MaturityRating

    @Test
    void andBelowIncludesTheRatingItselfAndEverythingYounger() {
        assertThat(TV_PG.andBelow()).containsExactly(TV_Y, TV_Y7, TV_G, TV_PG);
        assertThat(TV_Y.andBelow()).containsExactly(TV_Y);
        assertThat(TV_MA.andBelow()).hasSize(MaturityRating.values().length);
    }

    @Test
    void labelIsHowPeopleWriteTheRating() {
        assertThat(TV_Y7.label()).isEqualTo("TV-Y7");
        assertThat(TV_MA.label()).isEqualTo("TV-MA");
    }

    // ------------------------------------------------------------ Profile rules

    @Test
    void noLimitMeansEveryRating() {
        assertThat(adult().allowedRatings()).containsExactly(MaturityRating.values());
        assertThat(child(null).allowedRatings()).containsExactly(MaturityRating.values());
    }

    @Test
    void childLimitRestrictsRatings() {
        assertThat(child(TV_Y7).allowedRatings()).containsExactly(TV_Y, TV_Y7);
    }

    @Test
    void onlyChildProfilesAcceptParentalControls() {
        Profile parent = adult();
        Show show = new Show("Bluey", 2018, "Kids & Family", TV_Y, "");

        assertThatThrownBy(() -> parent.changeMaxRating(TV_PG)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> parent.hide(show)).isInstanceOf(IllegalStateException.class);
        assertThat(parent.getMaxRating()).isNull();
    }

    @Test
    void hidingIsIdempotentAndReversible() {
        Profile kid = child(TV_Y7);
        Show show = new Show("Bluey", 2018, "Kids & Family", TV_Y, "");

        kid.hide(show);
        kid.hide(show);
        assertThat(kid.getHiddenShows()).containsExactly(show);

        kid.unhide(show);
        assertThat(kid.getHiddenShows()).isEmpty();
    }

    @Test
    void hiddenShowsCannotBeModifiedFromOutside() {
        Profile kid = child(TV_Y7);
        Show show = new Show("Bluey", 2018, "Kids & Family", TV_Y, "");

        assertThatThrownBy(() -> kid.getHiddenShows().add(show))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
