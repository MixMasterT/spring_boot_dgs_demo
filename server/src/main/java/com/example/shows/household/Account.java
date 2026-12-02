package com.example.shows.household;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/**
 * A household. Login credentials arrive in Phase 4 (Flyway V2).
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

    protected Account() {
    }

    public Account(String name) {
        this.name = name;
    }

    public Long getId() { return id; }
    public String getName() { return name; }

    @Override
    public String toString() {
        return "Account[" + id + ", " + name + "]";
    }
}
