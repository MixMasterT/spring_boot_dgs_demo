package com.example.shows.household;

import com.example.shows.catalog.MaturityRating;
import com.example.shows.catalog.Show;
import com.example.shows.catalog.ShowRepository;
import com.example.shows.security.CurrentViewer;
import com.example.shows.security.ViewerContext;
import com.netflix.graphql.dgs.exceptions.DgsBadRequestException;
import com.netflix.graphql.dgs.exceptions.DgsEntityNotFoundException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business logic for parental controls, kept out of the GraphQL layer so it can be
 * reused (REST, a job, tests) and so each operation runs in exactly one transaction.
 *
 * @Transactional: Spring opens a transaction before the method and commits after it
 * returns (or rolls back if it throws). Entities loaded inside are "managed", so
 * field changes are saved automatically at commit.
 *
 * @PreAuthorize: Spring checks the expression BEFORE the method runs, and throws
 * AccessDeniedException (a PERMISSION_DENIED GraphQL error) if it's false.
 * "@currentViewer" refers to the CurrentViewer bean. The rule sits on the service, not the
 * GraphQL layer, so every way of reaching these methods is protected.
 * @PreAuthorize answers "is the caller an adult?". Whose child it is gets checked in
 * childProfile(): an adult may manage only children in their own household.
 *
 * Tradeoff: this throws DGS exception types, which ties the service to GraphQL. They
 * map straight to clean API errors (NOT_FOUND, BAD_REQUEST). A custom exception
 * handler could remove that coupling later.
 */
@Service
public class ParentalControlsService {

    private final ProfileRepository profileRepository;
    private final ShowRepository showRepository;
    private final CurrentViewer currentViewer;

    public ParentalControlsService(ProfileRepository profileRepository, ShowRepository showRepository,
                                   CurrentViewer currentViewer) {
        this.profileRepository = profileRepository;
        this.showRepository = showRepository;
        this.currentViewer = currentViewer;
    }

    @PreAuthorize("@currentViewer.isAdult()")
    @Transactional
    public Profile setMaxRating(long profileId, MaturityRating rating) {
        Profile profile = childProfile(profileId);
        profile.changeMaxRating(rating); // no save(): dirty checking writes the UPDATE at commit
        return profile;
    }

    @PreAuthorize("@currentViewer.isAdult()")
    @Transactional
    public Profile hideShow(long profileId, long showId) {
        Profile profile = childProfile(profileId);
        profile.hide(show(showId)); // join-table INSERT at commit
        return profile;
    }

    @PreAuthorize("@currentViewer.isAdult()")
    @Transactional
    public Profile unhideShow(long profileId, long showId) {
        Profile profile = childProfile(profileId);
        profile.unhide(show(showId)); // join-table DELETE at commit
        return profile;
    }

    private Show show(long showId) {
        return showRepository.findById(showId)
                .orElseThrow(() -> new DgsEntityNotFoundException("Show " + showId + " not found"));
    }

    /**
     * Loads the profile to change and enforces the ownership rule.
     *
     * Order matters: the household check comes BEFORE the child check. Otherwise asking
     * about another household's adult would answer "only child profiles", which confirms
     * that the profile exists. Anything outside your household is simply "not found".
     */
    private Profile childProfile(long profileId) {
        ViewerContext viewer = currentViewer.require();

        Profile profile = profileRepository.findById(profileId)
                .filter(p -> p.getAccount().getId() == viewer.accountId()) // same household only (prevents IDOR)
                .orElseThrow(() -> new DgsEntityNotFoundException("Profile " + profileId + " not found"));

        if (profile.getProfileType() != ProfileType.CHILD) {
            throw new DgsBadRequestException("Parental controls apply only to child profiles");
        }
        return profile;
    }
}
