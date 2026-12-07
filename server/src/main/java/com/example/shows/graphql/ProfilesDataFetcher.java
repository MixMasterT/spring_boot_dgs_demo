package com.example.shows.graphql;

import com.example.shows.codegen.types.Profile;
import com.example.shows.codegen.types.Show;
import com.example.shows.household.ProfileRepository;
import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsData;
import com.netflix.graphql.dgs.DgsDataFetchingEnvironment;
import com.netflix.graphql.dgs.DgsQuery;
import com.netflix.graphql.dgs.InputArgument;
import org.dataloader.DataLoader;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@DgsComponent
public class ProfilesDataFetcher {

    private final ProfileRepository profileRepository;

    public ProfilesDataFetcher(ProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    /** Temporary: every profile in every household (Phase 3 scopes this to the logged-in household). */
    @DgsQuery
    public List<Profile> profiles() {
        return profileRepository.findAll(Sort.by("id")).stream()
                .map(GraphQlMapper::toGraphQl)
                .toList();
    }

    /** Unknown or malformed id -> null, which the schema allows (profile(id: ID!): Profile). */
    @DgsQuery
    public Profile profile(@InputArgument String id) {
        return GraphQlMapper.parseId(id)
                .flatMap(profileRepository::findById)
                .map(GraphQlMapper::toGraphQl)
                .orElse(null);
    }

    /**
     * A *field* resolver, not a query: DGS calls this for Profile.hiddenShows, once per
     * profile, and only when the query asks for hiddenShows. getSource() is the parent
     * object: the Profile returned by the methods above.
     *
     * It doesn't query the database itself. It asks the DataLoader for this profile's
     * shows and returns a *future* (a promise). DGS batches all those requests into a
     * single HiddenShowsDataLoader.load(...) call. See that class for the N+1 story.
     */
    @DgsData(parentType = "Profile", field = "hiddenShows")
    public CompletableFuture<List<Show>> hiddenShows(DgsDataFetchingEnvironment dfe) {
        Profile profile = dfe.getSource();
        DataLoader<Long, List<Show>> loader = dfe.getDataLoader(HiddenShowsDataLoader.class);
        return loader.load(Long.parseLong(profile.getId()));
    }
}

