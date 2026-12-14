package com.upbunify.repository;

import com.upbunify.model.CommunityKind;
import com.upbunify.model.Subreddit;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SubredditRepository extends JpaRepository<Subreddit, UUID> {

    // Cu creatorul: SubredditMapper îl citește după ce tranzacția s-a închis (open-in-view e oprit).
    // LOAD, nu FETCH (implicit): cu FETCH, facultatea și părintele deveneau lazy și maparea dădea 500.
    @EntityGraph(attributePaths = "creator", type = EntityGraph.EntityGraphType.LOAD)
    Optional<Subreddit> findByName(String name);

    @Override
    @EntityGraph(attributePaths = "creator", type = EntityGraph.EntityGraphType.LOAD)
    List<Subreddit> findAll();

    void deleteByName(String name);

    boolean existsByName(String name);

    boolean existsByNameIgnoreCase(String name);

    @EntityGraph(attributePaths = "creator", type = EntityGraph.EntityGraphType.LOAD)
    List<Subreddit> findByCreator_Username(String username);

    Optional<Subreddit> findByFaculty_IdAndKind(Short facultyId, CommunityKind kind);

    /** SELECT ... FOR UPDATE: doi moderatori care fixează în același timp se așteaptă unul pe altul. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Subreddit s WHERE s.id = :id")
    Optional<Subreddit> lockById(@Param("id") UUID id);

    /** Un singur UPDATE, ca două postări simultane să nu-și piardă una alteia incrementul. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Subreddit s SET s.postCount = s.postCount + :delta WHERE s.id = :id")
    void changePostCount(@Param("id") UUID id, @Param("delta") long delta);

    /** Recalculează post_count în comunitățile unde a postat autorul, după ce postările lui au fost șterse. */
    @Modifying
    @Query(value = """
            UPDATE subreddits s
            SET post_count = (SELECT count(*) FROM posts p WHERE p.subreddit_id = s.id AND p.deleted_at IS NULL AND p.status = 'PUBLISHED')
            WHERE s.id IN (SELECT p.subreddit_id FROM posts p WHERE p.author_id = :authorId)
            """, nativeQuery = true)
    void recountPostCountsForAuthor(@Param("authorId") Long authorId);

    /** Aceeași regulă ca la ștergerea manuală: pleacă doar comunitățile în care nu s-a postat niciodată. */
    @Modifying
    @Query("DELETE FROM Subreddit s WHERE s.creator.id = :creatorId AND NOT EXISTS (SELECT p FROM Post p WHERE p.subreddit = s)")
    void deleteEmptyByCreatorId(@Param("creatorId") Long creatorId);
}
