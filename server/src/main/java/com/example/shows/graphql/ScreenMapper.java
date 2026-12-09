package com.example.shows.graphql;

import com.example.shows.codegen.types.HeroBanner;
import com.example.shows.codegen.types.RatingLimitSelector;
import com.example.shows.codegen.types.Screen;
import com.example.shows.codegen.types.SectionHeader;
import com.example.shows.codegen.types.ShowRow;
import com.example.shows.codegen.types.ShowVisibility;
import com.example.shows.codegen.types.ShowVisibilityList;
import com.example.shows.codegen.types.UiComponent;
import com.example.shows.screen.ScreenComponent;
import com.example.shows.screen.ScreenModel;

/**
 * Screen model (sealed records) -> codegen-generated GraphQL types.
 *
 * The switch has NO default branch on purpose. Because ScreenComponent is sealed, the
 * compiler knows every possible case and checks that each one is handled.
 */
final class ScreenMapper {

    private ScreenMapper() {
    }

    static Screen toGraphQl(ScreenModel model) {
        return Screen.newBuilder()
                .name(model.name())
                .title(model.title())
                .components(model.components().stream().map(ScreenMapper::component).toList())
                .build();
    }

    // Pattern matching for switch (Java 21): each case both checks the type and binds a
    // typed variable (hero, row, ...), so no casts are needed.
    static UiComponent component(ScreenComponent component) {
        return switch (component) {
            case ScreenComponent.Hero hero -> HeroBanner.newBuilder()
                    .id(hero.id())
                    .show(GraphQlMapper.toGraphQl(hero.show()))
                    .tagline(hero.tagline())
                    .build();

            case ScreenComponent.Row row -> ShowRow.newBuilder()
                    .id(row.id())
                    .title(row.title())
                    .shows(row.shows().stream().map(GraphQlMapper::toGraphQl).toList())
                    .build();

            case ScreenComponent.Header header -> SectionHeader.newBuilder()
                    .id(header.id())
                    .title(header.title())
                    .subtitle(header.subtitle())
                    .build();

            case ScreenComponent.RatingSelector selector -> RatingLimitSelector.newBuilder()
                    .id(selector.id())
                    .profile(GraphQlMapper.toGraphQl(selector.child()))
                    .options(selector.options())
                    .build();

            case ScreenComponent.VisibilityList list -> ShowVisibilityList.newBuilder()
                    .id(list.id())
                    .profile(GraphQlMapper.toGraphQl(list.child()))
                    .shows(list.shows().stream()
                            .map(toggle -> ShowVisibility.newBuilder()
                                    .show(GraphQlMapper.toGraphQl(toggle.show()))
                                    .hidden(toggle.hidden())
                                    .build())
                            .toList())
                    .build();
        };
    }
}
