package com.example.shows.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * JPA entity: one instance = one row in the {@code show} table.
 *
 * Column names: Spring Boot's naming strategy turns camelCase fields into
 * snake_case columns, so {@code releaseYear} maps to {@code release_year}
 * without an explicit @Column(name = ...).
 */
@Entity
@Table(name = "show")
public class Show {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // Postgres assigns the id ("generated always as identity")
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private int releaseYear;

    @Column(nullable = false)
    private String genre;

    @Enumerated(EnumType.STRING) // store "TV_PG", never the enum's position number
    @Column(nullable = false)
    private MaturityRating rating;

    @Column(nullable = false)
    private String description;

    /** Required by JPA: Hibernate creates the object first, then fills in the fields. */
    protected Show() {
    }

    public Show(String title, int releaseYear, String genre, MaturityRating rating, String description) {
        this.title = title;
        this.releaseYear = releaseYear;
        this.genre = genre;
        this.rating = rating;
        this.description = description;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public int getReleaseYear() { return releaseYear; }
    public String getGenre() { return genre; }
    public MaturityRating getRating() { return rating; }
    public String getDescription() { return description; }

    @Override
    public String toString() {
        return "Show[" + id + ", " + title + ", " + rating + "]";
    }
}
