package com.example.shows.graphql;

import com.example.shows.catalog.ShowRepository;
import com.example.shows.codegen.types.Show;
import com.netflix.graphql.dgs.DgsDataLoader;
import org.dataloader.MappedBatchLoader;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Batches Profile.hiddenShows lookups.
 *
 * Without it, `profiles { hiddenShows { title } }` runs 1 query for the profiles plus
 * 1 per profile (N+1). With it, the field resolver only *registers* each profile id
 * ("I'll need hidden shows for 4"); once DGS has collected all the ids for that level
 * of the query, it calls load() ONCE with the whole set: 1 + 1 queries in total.
 *
 * MappedBatchLoader: we return a Map from key (profile id) to value (that profile's shows).
 */
@DgsDataLoader(name = "hiddenShows")
public class HiddenShowsDataLoader implements MappedBatchLoader<Long, List<Show>> {

    private final ShowRepository showRepository;

    public HiddenShowsDataLoader(ShowRepository showRepository) {
        this.showRepository = showRepository;
    }

    @Override
    public CompletionStage<Map<Long, List<Show>>> load(Set<Long> profileIds) {
        // Every requested id gets an entry, even with nothing hidden: a missing key
        // would resolve to null, and the schema promises hiddenShows: [Show!]!
        Map<Long, List<Show>> byProfile = new HashMap<>();
        profileIds.forEach(id -> byProfile.put(id, new ArrayList<>()));

        for (var row : showRepository.findHiddenForProfiles(profileIds)) {
            byProfile.get(row.profileId()).add(GraphQlMapper.toGraphQl(row.show()));
        }
        // The work is already done (synchronously); hand back a finished future.
        return CompletableFuture.completedFuture(byProfile);
    }
}
