package com.example.shows.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data repository. This is only an interface: Spring generates the
 * implementation at startup.
 *
 * Inherited from JpaRepository<Show, Long> (entity type, id type):
 * findAll(), findById(id), count(), save(show), deleteById(id), ...
 */
public interface ShowRepository extends JpaRepository<Show, Long> {

    // "Derived queries": Spring parses the method name into a query.
    //   findAllByOrderByTitleAsc           -> select s from Show s order by s.title asc
    //   findByTitleContainingIgnoreCase... -> ... where lower(s.title) like lower('%' || ? || '%')
    //   findByRatingIn...                  -> ... where s.rating in (?, ?, ...)

    List<Show> findAllByOrderByTitleAsc();

    Optional<Show> findByTitle(String title);

    List<Show> findByTitleContainingIgnoreCaseOrderByTitleAsc(String text);

    List<Show> findByRatingInOrderByTitleAsc(Collection<MaturityRating> ratings);

    List<Show> findByTitleContainingIgnoreCaseAndRatingInOrderByTitleAsc(String text,
                                                                        Collection<MaturityRating> ratings);

    /**
     * Hidden shows for MANY profiles in one query (used by the DataLoader).
     * "select new ..." builds a ProfileHiddenShow record per row: the profile id
     * plus the Show entity, so the caller can group shows by profile.
     */
    @Query("""
            select new com.example.shows.catalog.ProfileHiddenShow(p.id, h)
            from Profile p join p.hiddenShows h
            where p.id in :profileIds
            order by h.title
            """)
    List<ProfileHiddenShow> findHiddenForProfiles(@Param("profileIds") Collection<Long> profileIds);

    /**
     * When a name would get unreadable, write the query yourself in JPQL.
     * JPQL looks like SQL but uses entity and field names (Show, s.rating,
     * p.hiddenShows), not table and column names.
     *
     * Shows a profile may see: rating within the allowed set, and not hidden
     * for that profile.
     */
    @Query("""
            select s from Show s
            where s.rating in :ratings
              and s.id not in (
                  select h.id from Profile p join p.hiddenShows h
                  where p.id = :profileId)
            order by s.title
            """)
    List<Show> findVisibleTo(@Param("profileId") Long profileId,
                             @Param("ratings") Collection<MaturityRating> ratings);

    /**
     * findVisibleTo plus a case-insensitive title match. Pass "" to match every title
     * (like '%%' matches anything), so one query covers both cases.
     */
    @Query("""
            select s from Show s
            where s.rating in :ratings
              and lower(s.title) like lower(concat('%', :title, '%'))
              and s.id not in (
                  select h.id from Profile p join p.hiddenShows h
                  where p.id = :profileId)
            order by s.title
            """)
    List<Show> findVisibleToMatching(@Param("profileId") Long profileId,
                                     @Param("ratings") Collection<MaturityRating> ratings,
                                     @Param("title") String title);
}
