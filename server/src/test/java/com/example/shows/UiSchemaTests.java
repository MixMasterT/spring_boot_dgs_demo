package com.example.shows;

import com.netflix.graphql.dgs.DgsQueryExecutor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks the server-driven UI vocabulary using GraphQL introspection: asking the
 * schema about itself (the same mechanism GraphiQL's Docs panel uses). No data
 * fetchers run, so no login is needed.
 */
@SpringBootTest
class UiSchemaTests {

    @Autowired DgsQueryExecutor dgsQueryExecutor;

    @Test
    void uiComponentHasTheExpectedImplementations() {
        List<String> types = dgsQueryExecutor.executeAndExtractJsonPath(
                "{ __type(name: \"UiComponent\") { kind possibleTypes { name } } }",
                "data.__type.possibleTypes[*].name");

        assertThat(types).containsExactlyInAnyOrder(
                "HeroBanner", "ShowRow", "SectionHeader", "RatingLimitSelector", "ShowVisibilityList");
    }

    @Test
    void uiComponentIsAnInterface() {
        String kind = dgsQueryExecutor.executeAndExtractJsonPath(
                "{ __type(name: \"UiComponent\") { kind } }",
                "data.__type.kind");

        assertThat(kind).isEqualTo("INTERFACE");
    }
}
