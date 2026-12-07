package com.example.shows.catalog;

import com.example.shows.household.Profile;
import com.example.shows.household.ProfileRepository;
import com.example.shows.security.ViewerContext;
import com.netflix.graphql.dgs.exceptions.DgsBadRequestException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * What the active profile is allowed to see. The one place catalog rules live, so the
 * shows query (and, in Phase 4, the screen builder) can't disagree about them.
 *
 * Rules:
 *  - A profile must be selected: otherwise a child could skip "Who's watching?" and
 *    browse unrestricted.
 *  - The profile's own limit always applies (adults have none). The client may NARROW it
 *    with the maxRating argument, but never widen it.
 *  - Shows hidden for the profile never appear.
 */
@Service
public class CatalogService {

    private final ShowRepository shows;
    private final ProfileRepository profiles;

    public CatalogService(ShowRepository shows, ProfileRepository profiles) {
        this.shows = shows;
        this.profiles = profiles;
    }

    @Transactional(readOnly = true)
    public List<Show> visibleShows(ViewerContext viewer, String titleFilter, MaturityRating requestedMax) {
        if (!viewer.hasActiveProfile()) {
            throw new DgsBadRequestException("Select a profile first");
        }
        Profile profile = profiles.findByIdAndAccountId(viewer.profileId(), viewer.accountId())
                .orElseThrow(() -> new DgsBadRequestException("Select a profile first"));

        // e.g. Leo (TV_Y7) asking for TV_MA still gets TV_Y..TV_Y7; asking for TV_Y gets only TV_Y.
        List<MaturityRating> ratings = profile.allowedRatings().stream()
                .filter(rating -> requestedMax == null || rating.compareTo(requestedMax) <= 0)
                .toList();

        String title = (titleFilter == null) ? "" : titleFilter.strip();
        return shows.findVisibleToMatching(profile.getId(), ratings, title);
    }
}
