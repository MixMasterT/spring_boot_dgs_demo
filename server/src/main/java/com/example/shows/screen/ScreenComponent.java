package com.example.shows.screen;

import com.example.shows.catalog.MaturityRating;
import com.example.shows.catalog.Show;
import com.example.shows.household.Profile;

import java.util.List;

/**
 * The screen builder's own model of a UI component: plain records, no GraphQL types.
 *
 * SEALED: these nested records are the only implementations allowed, and the compiler
 * knows the full list. A `switch` over a ScreenComponent with no `default` branch is
 * checked for completeness: add a new record here and forget to handle it in
 * ScreenMapper, and the code won't compile.
 *
 * (The records live inside the interface, in the same file, so they're permitted
 * automatically; no `permits` clause is needed.)
 */
public sealed interface ScreenComponent {

    /** Stable id, used by the client as a React key (e.g. "rating:4"). */
    String id();

    record Hero(String id, Show show, String tagline) implements ScreenComponent {}

    record Row(String id, String title, List<Show> shows) implements ScreenComponent {}

    record Header(String id, String title, String subtitle) implements ScreenComponent {}

    record RatingSelector(String id, Profile child, List<MaturityRating> options) implements ScreenComponent {}

    record VisibilityList(String id, Profile child, List<ShowToggle> shows) implements ScreenComponent {}

    /** Not a component (doesn't implement ScreenComponent): one entry in a VisibilityList. */
    record ShowToggle(Show show, boolean hidden) {}
}
