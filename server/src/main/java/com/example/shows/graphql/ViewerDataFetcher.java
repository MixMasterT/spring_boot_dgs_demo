package com.example.shows.graphql;

import com.example.shows.codegen.types.Household;
import com.example.shows.codegen.types.Profile;
import com.example.shows.codegen.types.Viewer;
import com.example.shows.household.AccountRepository;
import com.example.shows.household.ProfileRepository;
import com.example.shows.security.CurrentViewer;
import com.example.shows.security.ProfileSelectionService;
import com.example.shows.security.ViewerContext;
import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsData;
import com.netflix.graphql.dgs.DgsDataFetchingEnvironment;
import com.netflix.graphql.dgs.DgsMutation;
import com.netflix.graphql.dgs.DgsQuery;
import com.netflix.graphql.dgs.InputArgument;
import com.netflix.graphql.dgs.exceptions.DgsEntityNotFoundException;

import java.util.List;

/** "Who am I?" and "Who's watching?": the viewer query and the selectProfile mutation. */
@DgsComponent
public class ViewerDataFetcher {

    private final CurrentViewer currentViewer;
    private final ProfileSelectionService profileSelection;
    private final AccountRepository accounts;
    private final ProfileRepository profiles;

    public ViewerDataFetcher(CurrentViewer currentViewer, ProfileSelectionService profileSelection,
                             AccountRepository accounts, ProfileRepository profiles) {
        this.currentViewer = currentViewer;
        this.profileSelection = profileSelection;
        this.accounts = accounts;
        this.profiles = profiles;
    }

    @DgsQuery
    public Viewer viewer() {
        ViewerContext viewer = currentViewer.require();

        var account = accounts.findById(viewer.accountId()).orElseThrow();
        Household household = Household.newBuilder()
                .id(String.valueOf(account.getId()))
                .name(account.getName())
                .build(); // profiles: resolved below, only if asked for

        Profile active = viewer.hasActiveProfile()
                ? profiles.findById(viewer.profileId()).map(GraphQlMapper::toGraphQl).orElse(null)
                : null;

        return Viewer.newBuilder().household(household).activeProfile(active).build();
    }

    /** Household.profiles: the household's profiles, in creation order. */
    @DgsData(parentType = "Household", field = "profiles")
    public List<Profile> householdProfiles(DgsDataFetchingEnvironment dfe) {
        Household household = dfe.getSource();
        return profiles.findByAccountIdOrderByIdAsc(Long.parseLong(household.getId())).stream()
                .map(GraphQlMapper::toGraphQl)
                .toList();
    }

    @DgsMutation
    public Profile selectProfile(@InputArgument String profileId, @InputArgument String pin) {
        ViewerContext viewer = currentViewer.require();
        long id = GraphQlMapper.parseId(profileId)
                .orElseThrow(() -> new DgsEntityNotFoundException("Profile " + profileId + " not found"));

        var profile = profileSelection.select(viewer.accountId(), id, pin); // rules: same household, PIN
        currentViewer.activate(profile);                                    // remember it in the session
        return GraphQlMapper.toGraphQl(profile);
    }
}
