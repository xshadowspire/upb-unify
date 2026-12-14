package com.upbunify.repository;

import java.time.Instant;
import org.springframework.data.domain.Pageable;
import com.upbunify.model.Post;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PostRepository extends JpaRepository<Post, UUID> {

    /**
     * Id-urile unei pagini din feed-ul principal (architecture §8.5), cu postările publicate până la asOf și după since.
     * sort: NEW (cele mai noi), HOT (scor / (ore + 2)^1.5) sau TOP (scor); la egalitate, cele mai noi. Filtrele cu
     * valoarea '' sau 0 nu se aplică: type, facultatea comunității și comunitățile urmărite de followerId.
     */
    // shortcut: scorul se adună din post_votes la fiecare cerere și pagina vine cu OFFSET; ajung pentru un demo,
    // cu zeci de mii de postări trebuie posts.score ținut la zi la vot (architecture §5.2) și cursor pe scor.
    @Query(value = """
            SELECT p.id FROM posts p
            JOIN subreddits s ON s.id = p.subreddit_id
            WHERE p.deleted_at IS NULL AND p.status = 'PUBLISHED'
              AND p.created_at <= :asOf AND p.created_at > :since
              AND (:type = '' OR p.type = :type)
              AND (:facultyId = 0 OR s.faculty_id = :facultyId)
              AND (:followerId = 0 OR EXISTS (SELECT 1 FROM community_follows f
                                              WHERE f.community_id = p.subreddit_id AND f.account_id = :followerId))
            ORDER BY CASE :sort
                       WHEN 'HOT' THEN (SELECT COALESCE(SUM(v.vote_type), 0) FROM post_votes v WHERE v.post_id = p.id)
                                       / power(EXTRACT(EPOCH FROM (:asOf - p.created_at)) / 3600 + 2, 1.5)
                       WHEN 'TOP' THEN (SELECT COALESCE(SUM(v.vote_type), 0) FROM post_votes v WHERE v.post_id = p.id)
                     END DESC,
                     p.created_at DESC, p.id DESC
            LIMIT :limit OFFSET :offset
            """, nativeQuery = true)
    List<UUID> findHomeFeedIds(@Param("sort") String sort, @Param("asOf") Instant asOf, @Param("since") Instant since,
                               @Param("type") String type, @Param("facultyId") short facultyId,
                               @Param("followerId") long followerId, @Param("limit") int limit, @Param("offset") int offset);

    @Query("""
            SELECT p FROM Post p
            LEFT JOIN FETCH p.author
            LEFT JOIN FETCH p.subreddit
            WHERE p.id IN :ids
            """)
    List<Post> findWithAuthorAndSubredditByIdIn(@Param("ids") Collection<UUID> ids);

    /**
     * O pagină din feed-ul comunității: postările nesterse mai vechi decât cursorul (createdAt, id), cele mai noi
     * primele, fără cele din capul comunității (findCommunityTop), ca să nu apară de două ori.
     */
    @Query("""
            SELECT p FROM Post p
            LEFT JOIN FETCH p.author
            JOIN FETCH p.subreddit s
            WHERE s.name = :name
              AND p.deletedAt IS NULL AND p.status = com.upbunify.model.ContentStatus.PUBLISHED
              AND p.pinnedAt IS NULL
              AND (p.type <> com.upbunify.model.PostType.ANNOUNCEMENT OR p.createdAt <= :announcementsSince)
              AND (p.createdAt, p.id) < (:before, :beforeId)
            ORDER BY p.createdAt DESC, p.id DESC
            """)
    List<Post> findSubredditFeedPage(@Param("name") String name, @Param("announcementsSince") Instant announcementsSince,
                                     @Param("before") Instant before, @Param("beforeId") UUID beforeId, Pageable page);

    /** Capul unei comunități: postările fixate, apoi anunțurile mai noi decât announcementsSince. */
    @Query("""
            SELECT p FROM Post p
            LEFT JOIN FETCH p.author
            JOIN FETCH p.subreddit s
            WHERE s.name = :name
              AND p.deletedAt IS NULL AND p.status = com.upbunify.model.ContentStatus.PUBLISHED
              AND (p.pinnedAt IS NOT NULL
                   OR (p.type = com.upbunify.model.PostType.ANNOUNCEMENT AND p.createdAt > :announcementsSince))
            ORDER BY p.pinnedAt DESC NULLS LAST, p.createdAt DESC, p.id DESC
            """)
    List<Post> findCommunityTop(@Param("name") String name, @Param("announcementsSince") Instant announcementsSince);

    long countBySubreddit_IdAndPinnedAtIsNotNullAndDeletedAtIsNull(UUID subredditId);

    /** Biblioteca unei facultăți: materialele din toate comunitățile ei, cele mai noi primele. */
    @Query("""
            SELECT p FROM Post p
            LEFT JOIN FETCH p.author
            JOIN FETCH p.subreddit s
            WHERE s.faculty.slug = :slug
              AND p.type = com.upbunify.model.PostType.MATERIAL
              AND p.deletedAt IS NULL AND p.status = com.upbunify.model.ContentStatus.PUBLISHED
            ORDER BY p.createdAt DESC, p.id DESC
            """)
    List<Post> findFacultyMaterials(@Param("slug") String slug, Pageable page);

    @Query("""
            SELECT p FROM Post p
            LEFT JOIN FETCH p.author
            LEFT JOIN FETCH p.subreddit
            WHERE p.id = :id
            """)
    Optional<Post> findByIdWithAuthorAndSubreddit(@Param("id") UUID id);

    /** Blocată până la commit: un raport și o acțiune de moderator pe aceeași postare se așteaptă una pe alta. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Post p WHERE p.id = :id")
    Optional<Post> findByIdForUpdate(@Param("id") UUID id);


    boolean existsBySubreddit_Id(UUID subredditId);

    /** Pozele postărilor încă vizibile ale unui autor, ca să fie șterse din storage odată cu contul. */
    @Query("SELECT p.imageUrl FROM Post p WHERE p.author.id = :authorId AND p.deletedAt IS NULL AND p.imageUrl IS NOT NULL")
    List<String> findImageUrlsByAuthorId(@Param("authorId") Long authorId);

    /**
     * Șterge o postare încă vizibilă, într-un singur UPDATE: din două ștergeri simultane (două taburi), doar una
     * primește 1 și scade numărul de postări al comunității.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Post p SET p.deletedAt = :now WHERE p.id = :id AND p.deletedAt IS NULL")
    int softDeleteIfLive(@Param("id") UUID id, @Param("now") Instant now);

    /** Ștergerea contului: postările lui apar ca [deleted], comentariile celorlalți de sub ele rămân. */
    @Modifying
    @Query("UPDATE Post p SET p.deletedAt = :now WHERE p.author.id = :authorId AND p.deletedAt IS NULL")
    void softDeleteByAuthorId(@Param("authorId") Long authorId, @Param("now") Instant now);
}
