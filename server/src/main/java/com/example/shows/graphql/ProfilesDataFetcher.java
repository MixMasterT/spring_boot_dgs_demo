package com.example.shows.graphql;

import com.example.shows.catalog.ShowRepository;
import com.example.shows.codegen.types.Profile;
import com.example.shows.codegen.types.Show;
import com.example.shows.household.ProfileRepository;
import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsData;
import com.netflix.graphql.dgs.DgsDataFetchingEnvironment;
import com.netflix.graphql.dgs.DgsQuery;
import com.netflix.graphql.dgs.InputArgument;
import org.springframework.data.domain.Sort;

import java.util.List;

@DgsComponent
public class ProfilesDataFetcher {

    private final ProfileRepository profileRepository;
    private final ShowRepository showRepository;

    public ProfilesDataFetcher(ProfileRepository profileRepository, ShowRepository showRepository) {
        this.profileRepository = profileRepository;
        this.showRepository = showRepository;
    }

    /** Temporary: every profile in every household (Phase 4 scopes this to the logged-in household). */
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
     * A *field* resolver, not a query: DGS calls this for Profile.hiddenShows,
     * once per profile, and only when the query asks for hiddenShows.
     * getSource() is the parent object: the Profile returned by the methods above.
     *
     * Note the N+1 problem: `profiles { hiddenShows { title } }` runs one query for
     * the profiles plus one per profile here. The DataLoader roadmap item fixes that.
     */
    @DgsData(parentType = "Profile", field = "hiddenShows")
    public List<Show> hiddenShows(DgsDataFetchingEnvironment dfe) {
        Profile profile = dfe.getSource();
        Long profileId = Long.parseLong(profile.getId());
        return showRepository.findHiddenFor(profileId).stream()
                .map(GraphQlMapper::toGraphQl)
                .toList();
    }
}
