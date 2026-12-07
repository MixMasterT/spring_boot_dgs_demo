package com.example.shows.graphql;

import com.example.shows.codegen.types.Profile;
import com.example.shows.codegen.types.Show;
import com.example.shows.household.ProfileRepository;
import com.example.shows.security.CurrentViewer;
import com.example.shows.security.ViewerContext;
import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsData;
import com.netflix.graphql.dgs.DgsDataFetchingEnvironment;
import com.netflix.graphql.dgs.DgsQuery;
import com.netflix.graphql.dgs.InputArgument;
import org.dataloader.DataLoader;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@DgsComponent
public class ProfilesDataFetcher {

    private final ProfileRepository profileRepository;
    private final CurrentViewer currentViewer;

    public ProfilesDataFetcher(ProfileRepository profileRepository, CurrentViewer currentViewer) {
        this.profileRepository = profileRepository;
        this.currentViewer = currentViewer;
    }

    /** The viewer's household only. The filter is in the SQL, not applied afterwards in Java. */
    @DgsQuery
    public List<Profile> profiles() {
        ViewerContext viewer = currentViewer.require();
        return profileRepository.findByAccountIdOrderByIdAsc(viewer.accountId()).stream()
                .map(GraphQlMapper::toGraphQl)
                .toList();
    }

    /**
     * Unknown id, malformed id, or another household's id -> null. All three look the same,
     * so the query can't be used to discover which profile ids exist (prevents IDOR).
     */
    @DgsQuery
    public Profile profile(@InputArgument String id) {
        ViewerContext viewer = currentViewer.require();
        return GraphQlMapper.parseId(id)
                .flatMap(profileId -> profileRepository.findByIdAndAccountId(profileId, viewer.accountId()))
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

