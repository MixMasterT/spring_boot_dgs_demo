package com.example.shows;

import com.example.shows.household.ProfileRepository;
import com.example.shows.household.ProfileType;
import com.example.shows.security.CurrentViewer;
import com.example.shows.security.ViewerContext;

import java.util.Optional;

import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

/**
 * Shared test helper. DgsQueryExecutor skips HTTP, so there's no login or session in
 * tests; instead a test class declares `@MockitoBean CurrentViewer currentViewer` and
 * calls actAs(...) to say who is calling.
 */
final class TestViewers {

    private TestViewers() {
    }

    /** Make the mock CurrentViewer report this seeded profile as the active one. */
    static void actAs(CurrentViewer mock, ProfileRepository profiles, String household, String name) {
        var profile = profiles.findByAccount_NameAndDisplayName(household, name).orElseThrow();
        var viewer = new ViewerContext(profile.getAccount().getId(), profile.getId(), profile.getProfileType());
        reset(mock);
        when(mock.get()).thenReturn(Optional.of(viewer));
        when(mock.require()).thenReturn(viewer);
        when(mock.isAdult()).thenReturn(profile.getProfileType() == ProfileType.ADULT);
    }
}
