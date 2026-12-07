package com.example.shows;

import com.example.shows.household.ProfileRepository;
import com.example.shows.security.ProfileSelectionService;
import com.netflix.graphql.dgs.exceptions.DgsBadRequestException;
import com.netflix.graphql.dgs.exceptions.DgsEntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Login and "Who's watching?" rules, tested without HTTP.
 * Also proves the seeded hashes (made outside Java) work with Spring Security.
 */
@SpringBootTest
class SecurityTests {

    @Autowired UserDetailsService userDetailsService;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired ProfileSelectionService profileSelection;
    @Autowired ProfileRepository profiles;

    // ------------------------------------------------------------ login

    @Test
    void seededPasswordMatches() {
        UserDetails rivera = userDetailsService.loadUserByUsername("rivera@example.com");
        assertThat(passwordEncoder.matches("rivera-demo", rivera.getPassword())).isTrue();
        assertThat(passwordEncoder.matches("wrong", rivera.getPassword())).isFalse();
    }

    @Test
    void emailIsCaseInsensitive() {
        assertThat(userDetailsService.loadUserByUsername("Rivera@Example.COM").getUsername())
                .isEqualTo("rivera@example.com");
    }

    @Test
    void unknownEmailIsRejected() {
        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("nobody@example.com"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    // ------------------------------------------------------------ selecting a profile

    private long accountId(String household, String name) {
        return profiles.findByAccount_NameAndDisplayName(household, name).orElseThrow().getAccount().getId();
    }

    private long profileId(String household, String name) {
        return profiles.findByAccount_NameAndDisplayName(household, name).orElseThrow().getId();
    }

    @Test
    void adultWithCorrectPin() {
        long rivera = accountId("Rivera Household", "Maria");
        var maria = profileSelection.select(rivera, profileId("Rivera Household", "Maria"), "1111");
        assertThat(maria.getDisplayName()).isEqualTo("Maria");
    }

    @Test
    void adultWithWrongOrMissingPin() {
        long rivera = accountId("Rivera Household", "Maria");
        long maria = profileId("Rivera Household", "Maria");

        assertThatThrownBy(() -> profileSelection.select(rivera, maria, "9999"))
                .isInstanceOf(DgsBadRequestException.class);
        assertThatThrownBy(() -> profileSelection.select(rivera, maria, null))
                .isInstanceOf(DgsBadRequestException.class);
    }

    @Test
    void childNeedsNoPin() {
        long rivera = accountId("Rivera Household", "Leo");
        var leo = profileSelection.select(rivera, profileId("Rivera Household", "Leo"), null);
        assertThat(leo.getDisplayName()).isEqualTo("Leo");
    }

    @Test
    void anotherHouseholdsProfileLooksLikeItDoesNotExist() {
        long chen = accountId("Chen Household", "Wei");
        long leo = profileId("Rivera Household", "Leo");

        assertThatThrownBy(() -> profileSelection.select(chen, leo, null))
                .isInstanceOf(DgsEntityNotFoundException.class);
    }
}
