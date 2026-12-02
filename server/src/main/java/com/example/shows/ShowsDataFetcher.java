package com.example.shows;

import com.example.shows.catalog.ShowRepository;
import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsQuery;
import com.netflix.graphql.dgs.InputArgument;

import java.util.List;

/**
 * Resolves the {@code shows} query from the database.
 *
 * Constructor injection: Spring sees one constructor that needs a ShowRepository,
 * finds the generated repository, and passes it in. No @Autowired needed, and the
 * field can be final.
 */
@DgsComponent
public class ShowsDataFetcher {

    private final ShowRepository showRepository;

    public ShowsDataFetcher(ShowRepository showRepository) {
        this.showRepository = showRepository;
    }

    @DgsQuery
    public List<ShowView> shows(@InputArgument String titleFilter) {
        var entities = (titleFilter == null || titleFilter.isBlank())
                ? showRepository.findAllByOrderByTitleAsc()
                : showRepository.findByTitleContainingIgnoreCaseOrderByTitleAsc(titleFilter);

        // Map entities (storage) to API objects, so the GraphQL layer never holds
        // a JPA entity. Phase 2 replaces ShowView with codegen-generated types.
        return entities.stream()
                .map(show -> new ShowView(show.getTitle(), show.getReleaseYear()))
                .toList();
    }

    /** Shape of the GraphQL Show type: DGS reads title() and releaseYear() by field name. */
    record ShowView(String title, int releaseYear) {}
}
