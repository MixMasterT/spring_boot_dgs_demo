package com.example.shows;

import com.example.shows.household.ProfileRepository;
import com.example.shows.security.CurrentViewer;
import com.netflix.graphql.dgs.DgsQueryExecutor;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the N+1 fix by counting the SQL statements Hibernate actually runs.
 * Statistics are off by default (they cost a little), so this test turns them on.
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class HiddenShowsDataLoaderTests {

    @Autowired DgsQueryExecutor dgsQueryExecutor;
    @Autowired EntityManagerFactory entityManagerFactory;
    @Autowired ProfileRepository profiles;
    @MockitoBean CurrentViewer currentViewer; // a mock: adds no queries of its own

    @BeforeEach
    void loggedInAsMaria() {
        TestViewers.actAs(currentViewer, profiles, "Rivera Household", "Maria");
    }

    @Test
    void hiddenShowsForAllProfilesTakeTwoQueriesNotSix() {
        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.clear();

        List<String> allHiddenTitles = dgsQueryExecutor.executeAndExtractJsonPath(
                "{ profiles { displayName hiddenShows { title } } }",
                "data.profiles[*].hiddenShows[*].title");

        // 1 query for the household's 5 profiles + 1 batched query for all their hidden shows.
        // Without the DataLoader it would be 1 + 5 = 6.
        assertThat(stats.getPrepareStatementCount()).isEqualTo(2);
        // And the answers are still right: Sofia hides Nailed It!, Leo hides Pokémon.
        assertThat(allHiddenTitles).containsExactlyInAnyOrder("Nailed It!", "Pokémon");
    }

    @Test
    void profilesWithNothingHiddenGetAnEmptyList() {
        List<Object> mariasHidden = dgsQueryExecutor.executeAndExtractJsonPath(
                "{ profiles { displayName hiddenShows { title } } }",
                "data.profiles[?(@.displayName == 'Maria')].hiddenShows");

        // One match (Maria), whose hiddenShows is an empty list, not null.
        assertThat(mariasHidden).hasSize(1);
        assertThat((List<?>) mariasHidden.get(0)).isEmpty();
    }
}
