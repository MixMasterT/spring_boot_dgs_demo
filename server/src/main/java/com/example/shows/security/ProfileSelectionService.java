package com.example.shows.security;

import com.example.shows.household.Profile;
import com.example.shows.household.ProfileRepository;
import com.netflix.graphql.dgs.exceptions.DgsBadRequestException;
import com.netflix.graphql.dgs.exceptions.DgsEntityNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The rules for "Who's watching?": you can pick only profiles in your own household,
 * and a PIN-protected profile needs its PIN. Kept separate from the session handling
 * (CurrentViewer) so the rules can be tested on their own.
 */
@Service
public class ProfileSelectionService {

    private final ProfileRepository profiles;
    private final PasswordEncoder passwordEncoder;

    public ProfileSelectionService(ProfileRepository profiles, PasswordEncoder passwordEncoder) {
        this.profiles = profiles;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Profile select(long accountId, long profileId, String pin) {
        Profile profile = profiles.findById(profileId)
                // Another household's profile is reported exactly like a missing one,
                // so callers can't probe which ids exist (see the IDOR item in the README).
                .filter(p -> p.getAccount().getId() == accountId)
                .orElseThrow(() -> new DgsEntityNotFoundException("Profile " + profileId + " not found"));

        if (profile.isPinProtected()
                && (pin == null || !passwordEncoder.matches(pin, profile.pinHashForVerification()))) {
            throw new DgsBadRequestException("Incorrect PIN");
        }
        return profile;
    }
}
