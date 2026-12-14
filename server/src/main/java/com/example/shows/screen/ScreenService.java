package com.example.shows.screen;

import com.example.shows.catalog.CatalogService;
import com.example.shows.catalog.MaturityRating;
import com.example.shows.catalog.ProfileHiddenShow;
import com.example.shows.catalog.Show;
import com.example.shows.catalog.ShowRepository;
import com.example.shows.household.Profile;
import com.example.shows.household.ProfileRepository;
import com.example.shows.household.ProfileType;
import com.example.shows.screen.ScreenComponent.Header;
import com.example.shows.screen.ScreenComponent.Hero;
import com.example.shows.screen.ScreenComponent.RatingSelector;
import com.example.shows.screen.ScreenComponent.Row;
import com.example.shows.screen.ScreenComponent.ShowToggle;
import com.example.shows.screen.ScreenComponent.VisibilityList;
import com.example.shows.security.ViewerContext;
import com.netflix.graphql.dgs.exceptions.DgsBadRequestException;
import com.netflix.graphql.dgs.exceptions.DgsEntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Decides what's on a screen for the active profile. This is the "server" in
 * server-driven UI: all role logic lives here, none of it in the client.
 *
 * What a profile may watch comes from CatalogService, the same rules the shows query
 * uses, so the screen and the API can never disagree.
 */
@Service
public class ScreenService {

    private static final Comparator<Show> NEWEST_FIRST =
            Comparator.comparingInt(Show::getReleaseYear).reversed().thenComparing(Show::getTitle);

    private final CatalogService catalog;
    private final ProfileRepository profiles;
    private final ShowRepository shows;

    public ScreenService(CatalogService catalog, ProfileRepository profiles, ShowRepository shows) {
        this.catalog = catalog;
        this.profiles = profiles;
        this.shows = shows;
    }

    @Transactional(readOnly = true)
    public ScreenModel build(String name, ViewerContext viewer) {
        if (!"home".equals(name)) {
            throw new DgsEntityNotFoundException("Screen " + name + " not found");
        }
        if (!viewer.hasActiveProfile()) {
            throw new DgsBadRequestException("Select a profile first");
        }
        Profile active = profiles.findByIdAndAccountId(viewer.profileId(), viewer.accountId())
                .orElseThrow(() -> new DgsBadRequestException("Select a profile first"));

        List<ScreenComponent> components = new ArrayList<>(browse(viewer, active));

        // The role decision. A switch EXPRESSION (it produces a value) must cover every
        // enum constant: add a TEEN profile type and this stops compiling until it's handled.
        List<ScreenComponent> roleSpecific = switch (active.getProfileType()) {
            case CHILD -> List.of();                    // children only browse
            case ADULT -> parentalControls(active);     // adults also manage their children
        };
        components.addAll(roleSpecific);

        return new ScreenModel(name, "Hi, " + active.getDisplayName(), components);
    }

    /** Hero + one row per genre, from what this profile is allowed to see. */
    private List<ScreenComponent> browse(ViewerContext viewer, Profile active) {
        List<Show> visible = catalog.visibleShows(viewer, null, null);
        List<ScreenComponent> components = new ArrayList<>();
        if (visible.isEmpty()) {
            return components;
        }

        Show featured = visible.stream().sorted(NEWEST_FIRST).findFirst().orElseThrow();
        String tagline = active.getProfileType() == ProfileType.CHILD
                ? "Picked for " + active.getDisplayName()
                : "New and popular";
        components.add(new Hero("hero", featured, tagline));

        // TreeMap: genres in alphabetical order, so the screen is the same every time.
        Map<String, List<Show>> byGenre = visible.stream()
                .collect(Collectors.groupingBy(Show::getGenre, TreeMap::new, Collectors.toList()));
        byGenre.forEach((genre, genreShows) ->
                components.add(new Row("row:" + slug(genre), genre, genreShows)));

        return components;
    }

    /** One section per child in the adult's household: a heading, a rating picker, show switches. */
    private List<ScreenComponent> parentalControls(Profile adult) {
        List<Profile> children = profiles.findByAccountIdOrderByIdAsc(adult.getAccount().getId()).stream()
                .filter(p -> p.getProfileType() == ProfileType.CHILD)
                .toList();
        if (children.isEmpty()) {
            return List.of();
        }

        // Hidden shows for ALL children in one query (the same N+1 lesson as the DataLoader).
        Map<Long, Set<Long>> hiddenIdsByChild = shows.findHiddenForProfiles(
                        children.stream().map(Profile::getId).toList()).stream()
                .collect(Collectors.groupingBy(ProfileHiddenShow::profileId,
                        Collectors.mapping(row -> row.show().getId(), Collectors.toSet())));

        List<ScreenComponent> components = new ArrayList<>();
        components.add(new Header("controls", "Parental controls",
                "Set limits and hide shows for each child"));

        for (Profile child : children) {
            Set<Long> hidden = hiddenIdsByChild.getOrDefault(child.getId(), Set.of());
            String limit = child.getMaxRating() == null ? "No limit" : "Limit: " + child.getMaxRating().label();

            components.add(new Header("child:" + child.getId(), child.getDisplayName(), limit));
            components.add(new RatingSelector("rating:" + child.getId(), child, List.of(MaturityRating.values())));
            components.add(new VisibilityList("visibility:" + child.getId(), child,
                    shows.findByRatingInOrderByTitleAsc(child.allowedRatings()).stream()
                            .map(show -> new ShowToggle(show, hidden.contains(show.getId())))
                            .toList()));
        }
        return components;
    }

    /** "Sci-Fi & Fantasy" -> "sci-fi-fantasy": readable, stable component ids. */
    private static String slug(String text) {
        return text.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }
}
