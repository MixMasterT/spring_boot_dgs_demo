package com.example.shows.household;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/**
 * A household, and the unit you log in as (email + password).
 *
 * The created_at column exists in the table but isn't mapped: the database
 * fills it in, and no code needs it yet. Hibernate's "validate" only checks
 * the columns that ARE mapped.
 */
@Entity
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    /** Login name. Nullable in the database: an account without one can't log in. */
    private String email;

    /** Never the password itself: a "{bcrypt}..." hash. No getter for logging/serializing by accident. */
    private String passwordHash;

    protected Account() {
    }

    public Account(String name) {
        this.name = name;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }

    /** Only for Spring Security's password check. */
    public String passwordHashForAuthentication() { return passwordHash; }

    @Override
    public String toString() {
        return "Account[" + id + ", " + name + "]";
    }
}
