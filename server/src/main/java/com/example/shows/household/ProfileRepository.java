package com.example.shows.household;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProfileRepository extends JpaRepository<Profile, Long> {

    /** "AccountId" walks the relationship: profile.account.id. */
    List<Profile> findByAccountIdOrderByIdAsc(Long accountId);

    /** A profile, but only if it belongs to this account. */
    Optional<Profile> findByIdAndAccountId(Long id, Long accountId);

    /** "Account_Name" also walks it (the underscore makes the path explicit): profile.account.name. */
    Optional<Profile> findByAccount_NameAndDisplayName(String accountName, String displayName);
}
