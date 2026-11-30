package com.example.shows;

import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsQuery;
import com.netflix.graphql.dgs.InputArgument;

import java.util.List;

/**
 * Straight from the DGS getting-started guide: an in-memory list, no database yet.
 * Milestone: `{ shows { title releaseYear } }` works in GraphiQL.
 */
@DgsComponent
public class ShowsDataFetcher {

    private final List<Show> shows = List.of(
            new Show("Stranger Things", 2016),
            new Show("Ozark", 2017),
            new Show("The Crown", 2016),
            new Show("Dead to Me", 2019),
            new Show("Orange is the New Black", 2013)
    );

    @DgsQuery
    public List<Show> shows(@InputArgument String titleFilter) {
        if (titleFilter == null) {
            return shows;
        }
        return shows.stream()
                .filter(s -> s.title().contains(titleFilter))
                .toList();
    }

    record Show(String title, int releaseYear) {}
}
