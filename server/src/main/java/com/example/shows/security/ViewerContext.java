package com.example.shows.security;

import com.example.shows.household.ProfileType;

/**
 * Java-side twin of the GraphQL Viewer type (named differently so the two classes
 * don't collide in imports).
 *
 * Who is making the current request: the logged-in household, plus the profile chosen
 * on the "Who's watching?" screen. profileId and profileType are null until a profile
 * has been selected.
 *
 * A plain record (ids and an enum, no entities), so it's safe to pass anywhere.
 */
public record ViewerContext(long accountId, Long profileId, ProfileType profileType) {

    public boolean hasActiveProfile() {
        return profileId != null;
    }

    public boolean isAdult() {
        return profileType == ProfileType.ADULT;
    }
}
