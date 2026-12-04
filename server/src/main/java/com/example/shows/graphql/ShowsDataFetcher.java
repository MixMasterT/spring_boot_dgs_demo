package com.example.shows.graphql;

import com.example.shows.catalog.MaturityRating;
import com.example.shows.catalog.ShowRepository;
import com.example.shows.codegen.types.Show;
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

    /**
     * DGS converts the GraphQL enum argument (e.g. TV_PG) into our Java enum,
     * thanks to the typeMapping in build.gradle.kts.
     */
    @DgsQuery
    public List<Show> shows(@InputArgument String titleFilter,
                            @InputArgument MaturityRating maxRating) {
        List<MaturityRating> ratings = (maxRating == null)
                ? List.of(MaturityRating.values())
                : maxRating.andBelow();

        var entities = (titleFilter == null || titleFilter.isBlank())
                ? showRepository.findByRatingInOrderByTitleAsc(ratings)
                : showRepository.findByTitleContainingIgnoreCaseAndRatingInOrderByTitleAsc(titleFilter, ratings);

        return entities.stream().map(GraphQlMapper::toGraphQl).toList();
    }
}
