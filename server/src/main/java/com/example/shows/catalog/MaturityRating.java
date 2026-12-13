package com.example.shows.catalog;

import java.util.Arrays;
import java.util.List;

/**
 * US TV Parental Guidelines, from youngest to most mature.
 *
 * The declaration order IS the ordering. The database stores the
 * names as text (see V1 migration), so the order lives only here.
 */
public enum MaturityRating {
    TV_Y,
    TV_Y7,
    TV_G,
    TV_PG,
    TV_14,
    TV_MA;

    /** How the rating is written for people: TV_Y7 -> "TV-Y7". (The enum name is for code and the API.) */
    public String label() {
        return name().replace('_', '-');
    }

    /** This rating and every rating below it, e.g. TV_PG -> [TV_Y, TV_Y7, TV_G, TV_PG]. */
    public List<MaturityRating> andBelow() {
        return Arrays.stream(values())
                .filter(rating -> rating.compareTo(this) <= 0)
                .toList();
    }
}
