package com.example.shows.household;

import com.example.shows.catalog.MaturityRating;
import com.example.shows.catalog.Show;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** "Who's watching": one person in a household. */
@Entity
public class Profile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Many profiles belong to one account (the account_id foreign key).
     * LAZY: the Account is only loaded from the database if you call getAccount().
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id")
    private Account account;

    @Column(nullable = false)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProfileType profileType;

    /** Null means no limit. */
    @Enumerated(EnumType.STRING)
    private MaturityRating maxRating;

    @Column(nullable = false)
    private String avatarKey;

    /** Optional "{bcrypt}..." hash of a PIN. Null means the profile isn't locked. */
    private String pinHash;

    /**
     * Shows hidden for this profile, through the profile_hidden_show join table.
     * Collections are LAZY by default: the query runs the first time you touch the set,
     * and that must happen while a transaction is still open.
     */
    @ManyToMany
    @JoinTable(
            name = "profile_hidden_show",
            joinColumns = @JoinColumn(name = "profile_id"),
            inverseJoinColumns = @JoinColumn(name = "show_id"))
    private Set<Show> hiddenShows = new HashSet<>();

    protected Profile() {
    }

    public Profile(Account account, String displayName, ProfileType profileType,
                   MaturityRating maxRating, String avatarKey) {
        this.account = account;
        this.displayName = displayName;
        this.profileType = profileType;
        this.maxRating = maxRating;
        this.avatarKey = avatarKey;
    }

    /** Ratings this profile may watch: everything if there's no limit. */
    public List<MaturityRating> allowedRatings() {
        return maxRating == null ? List.of(MaturityRating.values()) : maxRating.andBelow();
    }

    public boolean isAdult() {
        return profileType == ProfileType.ADULT;
    }

    public boolean isPinProtected() {
        return pinHash != null;
    }

    /** Only for checking a PIN with the PasswordEncoder; never expose it through the API. */
    public String pinHashForVerification() {
        return pinHash;
    }

    public Long getId() { return id; }
    public Account getAccount() { return account; }
    public String getDisplayName() { return displayName; }
    public ProfileType getProfileType() { return profileType; }
    public MaturityRating getMaxRating() { return maxRating; }
    public String getAvatarKey() { return avatarKey; }

    /** Read-only view; changes go through the methods below, which enforce the rules. */
    public Set<Show> getHiddenShows() {
        return Collections.unmodifiableSet(hiddenShows);
    }

    /** Null removes the limit. */
    public void changeMaxRating(MaturityRating rating) {
        requireChild();
        this.maxRating = rating;
    }

    public void hide(Show show) {
        requireChild();
        hiddenShows.add(show); // a Set: hiding twice is a no-op
    }

    public void unhide(Show show) {
        hiddenShows.remove(show);
    }

    /**
     * The entity protects its own rules, whoever calls it. The service checks the
     * same thing first so it can return a friendly API error.
     */
    private void requireChild() {
        if (profileType != ProfileType.CHILD) {
            throw new IllegalStateException("Parental controls apply only to child profiles");
        }
    }

    @Override
    public String toString() {
        // Don't include account or hiddenShows here: touching them would trigger lazy loading.
        return "Profile[" + id + ", " + displayName + ", " + profileType + "]";
    }
}
