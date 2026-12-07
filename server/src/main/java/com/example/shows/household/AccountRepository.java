package com.example.shows.household;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByName(String name);

    /** Login lookup: emails are matched case-insensitively (see the unique index in V2). */
    Optional<Account> findByEmailIgnoreCase(String email);
}
