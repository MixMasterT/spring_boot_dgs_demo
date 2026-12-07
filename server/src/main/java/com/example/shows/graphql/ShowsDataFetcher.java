package com.example.shows.graphql;

import com.example.shows.catalog.CatalogService;
import com.example.shows.catalog.MaturityRating;
import com.example.shows.codegen.types.Show;
import com.example.shows.security.CurrentViewer;
import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsQuery;
import com.netflix.graphql.dgs.InputArgument;

import java.util.List;

/**
 * Resolves the {@code shows} query: the catalog as the active profile is allowed to see it.
 * The rules themselves live in CatalogService.
 */
@DgsComponent
public class ShowsDataFetcher {

    private final CatalogService catalog;
    private final CurrentViewer currentViewer;

    public ShowsDataFetcher(CatalogService catalog, CurrentViewer currentViewer) {
        this.catalog = catalog;
        this.currentViewer = currentViewer;
    }

    /**
     * DGS converts the GraphQL enum argument (e.g. TV_PG) into our Java enum,
     * thanks to the typeMapping in build.gradle.kts.
     */
    @DgsQuery
    public List<Show> shows(@InputArgument String titleFilter,
                            @InputArgument MaturityRating maxRating) {
        return catalog.visibleShows(currentViewer.require(), titleFilter, maxRating).stream()
                .map(GraphQlMapper::toGraphQl)
                .toList();
    }
}
