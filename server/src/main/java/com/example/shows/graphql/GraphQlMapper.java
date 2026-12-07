package com.example.shows.graphql;

import com.example.shows.codegen.types.Profile;
import com.example.shows.codegen.types.Show;

import java.util.Optional;

/**
 * Converts JPA entities (storage) into codegen-generated GraphQL types (API).
 *
 * Both packages have a class named Show (and Profile). Java can import only one
 * of each by its short name, so this file imports the GraphQL types and refers to
 * the entities by their full names.
 */
final class GraphQlMapper {

    private GraphQlMapper() {
    }

    static Show toGraphQl(com.example.shows.catalog.Show entity) {
        return Show.newBuilder()
                .id(String.valueOf(entity.getId())) // GraphQL ID is a String; the database id is a Long
                .title(entity.getTitle())
                .releaseYear(entity.getReleaseYear())
                .genre(entity.getGenre())
                .rating(entity.getRating())
                .description(entity.getDescription())
                .build();
    }

    /**
     * Only plain fields. hiddenShows is left unset on purpose: a separate data fetcher
     * resolves it, and only when a query actually asks for it.
     */
    static Profile toGraphQl(com.example.shows.household.Profile entity) {
        return Profile.newBuilder()
                .id(String.valueOf(entity.getId()))
                .displayName(entity.getDisplayName())
                .profileType(entity.getProfileType())
                .maxRating(entity.getMaxRating())
                .avatarKey(entity.getAvatarKey())
                .pinProtected(entity.isPinProtected())
                .build();
    }

    /** "42" -> 42; anything that isn't a number -> empty (treated as "not found"). */
    static Optional<Long> parseId(String id) {
        try {
            return Optional.of(Long.parseLong(id));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
