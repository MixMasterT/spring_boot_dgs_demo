package com.example.shows.graphql;

import com.example.shows.codegen.types.Screen;
import com.example.shows.screen.ScreenService;
import com.example.shows.security.CurrentViewer;
import com.netflix.graphql.dgs.DgsComponent;
import com.netflix.graphql.dgs.DgsQuery;
import com.netflix.graphql.dgs.InputArgument;

/**
 * The server-driven UI entry point. Returns a list typed as the UiComponent interface;
 * DGS works out each element's GraphQL type (__typename) from its Java class name,
 * which codegen made identical (HeroBanner -> "HeroBanner").
 */
@DgsComponent
public class ScreenDataFetcher {

    private final ScreenService screens;
    private final CurrentViewer currentViewer;

    public ScreenDataFetcher(ScreenService screens, CurrentViewer currentViewer) {
        this.screens = screens;
        this.currentViewer = currentViewer;
    }

    @DgsQuery
    public Screen screen(@InputArgument String name) {
        return ScreenMapper.toGraphQl(screens.build(name, currentViewer.require()));
    }
}
