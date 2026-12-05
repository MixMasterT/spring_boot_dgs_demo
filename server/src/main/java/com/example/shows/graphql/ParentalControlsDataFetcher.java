package com.example.shows.graphql;

import com.example.shows.catalog.MaturityRating;
import com.example.shows.codegen.types.Profile;
import com.example.shows.household.ParentalControlsService;
import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsMutation;
import com.netflix.graphql.dgs.InputArgument;
import com.netflix.graphql.dgs.exceptions.DgsEntityNotFoundException;

/**
 * GraphQL layer for the parental-control mutations: parse the arguments, call the
 * service, map the result. No business rules here.
 */
@DgsComponent
public class ParentalControlsDataFetcher {

    private final ParentalControlsService parentalControls;

    public ParentalControlsDataFetcher(ParentalControlsService parentalControls) {
        this.parentalControls = parentalControls;
    }

    /** @DgsMutation is the mutation twin of @DgsQuery: maps to Mutation.setMaxRating. */
    @DgsMutation
    public Profile setMaxRating(@InputArgument String profileId,
                                @InputArgument MaturityRating rating) {
        var updated = parentalControls.setMaxRating(id(profileId, "Profile"), rating);
        // hiddenShows is still resolved by ProfilesDataFetcher's field resolver.
        return GraphQlMapper.toGraphQl(updated);
    }

    @DgsMutation
    public Profile hideShow(@InputArgument String profileId, @InputArgument String showId) {
        var updated = parentalControls.hideShow(id(profileId, "Profile"), id(showId, "Show"));
        return GraphQlMapper.toGraphQl(updated);
    }

    @DgsMutation
    public Profile unhideShow(@InputArgument String profileId, @InputArgument String showId) {
        var updated = parentalControls.unhideShow(id(profileId, "Profile"), id(showId, "Show"));
        return GraphQlMapper.toGraphQl(updated);
    }

    /** A malformed id can't match anything, so report it the same way as a missing one. */
    private static long id(String raw, String what) {
        return GraphQlMapper.parseId(raw)
                .orElseThrow(() -> new DgsEntityNotFoundException(what + " " + raw + " not found"));
    }
}
