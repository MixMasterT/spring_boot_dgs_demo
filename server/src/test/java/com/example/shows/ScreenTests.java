package com.example.shows;

import com.example.shows.household.ProfileRepository;
import com.example.shows.security.CurrentViewer;
import com.netflix.graphql.dgs.DgsQueryExecutor;
import graphql.ExecutionResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The server-driven UI contract: the SAME query for every viewer, different screens back.
 */
@SpringBootTest
class ScreenTests {

    /** What a client would send: one fragment per component type it knows how to draw. */
    private static final String HOME = """
            {
              screen(name: "home") {
                title
                components {
                  __typename
                  id
                  ... on HeroBanner { tagline show { title } }
                  ... on ShowRow { title shows { title rating } }
                  ... on SectionHeader { title subtitle }
                  ... on RatingLimitSelector { profile { displayName maxRating } options }
                  ... on ShowVisibilityList { profile { displayName } shows { hidden show { title } } }
                }
              }
            }""";

    @Autowired DgsQueryExecutor dgsQueryExecutor;
    @Autowired ProfileRepository profiles;
    @MockitoBean CurrentViewer currentViewer;

    private List<Map<String, Object>> homeComponentsFor(String household, String name) {
        TestViewers.actAs(currentViewer, profiles, household, name);
        return dgsQueryExecutor.executeAndExtractJsonPath(HOME, "data.screen.components");
    }

    private static List<String> typeNames(List<Map<String, Object>> components) {
        return components.stream().map(c -> (String) c.get("__typename")).toList();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> asList(Object value) {
        return (List<Map<String, Object>>) value;
    }

    // ------------------------------------------------------------ child

    @Test
    void childGetsAHeroAndRowsButNoControls() {
        List<Map<String, Object>> components = homeComponentsFor("Rivera Household", "Leo");
        List<String> types = typeNames(components);

        assertThat(types.get(0)).isEqualTo("HeroBanner");
        assertThat(types.subList(1, types.size())).containsOnly("ShowRow");
        assertThat(types).doesNotContain("RatingLimitSelector", "ShowVisibilityList", "SectionHeader");
    }

    @Test
    void childRowsRespectLimitAndHiddenShows() {
        List<String> ratingsAndTitles = homeComponentsFor("Rivera Household", "Leo").stream()
                .filter(c -> "ShowRow".equals(c.get("__typename")))
                .flatMap(row -> asList(row.get("shows")).stream())
                .map(show -> show.get("rating") + " " + show.get("title"))
                .toList();

        assertThat(ratingsAndTitles).hasSize(7)              // same 7 shows as the shows query
                .allMatch(s -> s.startsWith("TV_Y ") || s.startsWith("TV_Y7 "))
                .noneMatch(s -> s.endsWith("Pokémon"));     // hidden by a parent
    }

    @Test
    void childHeroIsPersonal() {
        Map<String, Object> hero = homeComponentsFor("Rivera Household", "Leo").get(0);

        assertThat(hero.get("tagline")).isEqualTo("Picked for Leo");
        assertThat(asMap(hero.get("show")).get("title")).isEqualTo("Bluey"); // newest allowed (2018), then by title
    }

    // ------------------------------------------------------------ adult

    @Test
    void adultGetsControlsForEachChildInTheirHousehold() {
        List<Map<String, Object>> components = homeComponentsFor("Rivera Household", "Maria");

        List<String> selectorChildren = components.stream()
                .filter(c -> "RatingLimitSelector".equals(c.get("__typename")))
                .map(c -> (String) asMap(c.get("profile")).get("displayName"))
                .toList();

        assertThat(selectorChildren).containsExactly("Sofia", "Leo", "Mia");
        assertThat(typeNames(components)).contains("HeroBanner", "ShowRow", "SectionHeader", "ShowVisibilityList");
    }

    @Test
    void visibilityListMarksHiddenShows() {
        Map<String, Object> leosList = homeComponentsFor("Rivera Household", "Maria").stream()
                .filter(c -> "ShowVisibilityList".equals(c.get("__typename")))
                .filter(c -> "Leo".equals(asMap(c.get("profile")).get("displayName")))
                .findFirst().orElseThrow();

        List<Map<String, Object>> toggles = asList(leosList.get("shows"));
        List<String> hidden = toggles.stream()
                .filter(t -> Boolean.TRUE.equals(t.get("hidden")))
                .map(t -> (String) asMap(t.get("show")).get("title"))
                .toList();

        assertThat(toggles).hasSize(8);                 // everything within TV_Y7, hidden or not
        assertThat(hidden).containsExactly("Pokémon");
    }

    @Test
    void adultSeesOnlyTheirOwnChildren() {
        List<String> selectorChildren = homeComponentsFor("Chen Household", "Wei").stream()
                .filter(c -> "RatingLimitSelector".equals(c.get("__typename")))
                .map(c -> (String) asMap(c.get("profile")).get("displayName"))
                .toList();

        assertThat(selectorChildren).containsExactly("Lily");
    }

    @Test
    void componentIdsAreUnique() {
        List<String> ids = homeComponentsFor("Rivera Household", "Maria").stream()
                .map(c -> (String) c.get("id"))
                .toList();

        assertThat(ids).doesNotHaveDuplicates();
    }

    // ------------------------------------------------------------ errors

    @Test
    void unknownScreenIsNotFound() {
        TestViewers.actAs(currentViewer, profiles, "Rivera Household", "Maria");

        ExecutionResult result = dgsQueryExecutor.execute("{ screen(name: \"nope\") { title } }");

        assertThat(result.getErrors()).hasSize(1);
        assertThat(result.getErrors().get(0).getMessage()).contains("not found");
    }
}
