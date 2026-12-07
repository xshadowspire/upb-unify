package com.upbunify.repository;

import java.time.Instant;
import org.springframework.data.domain.Pageable;
import com.upbunify.model.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PostRepository extends JpaRepository<Post, UUID> {

    /**
     * O pagina din feed: postarile nesterse mai vechi decat cursorul (createdAt, id), cele mai noi primele.
     * Id-ul departajeaza postarile create in aceeasi microsecunda. Comparatia pe pereche (rand) lasa
     * Postgres sa sara direct la cursor in idx_posts_feed, oricat de adanca e pagina.
     */
    @Query("""
            SELECT p FROM Post p
            LEFT JOIN FETCH p.author
            LEFT JOIN FETCH p.subreddit
            WHERE p.deletedAt IS NULL
              AND (p.createdAt, p.id) < (:before, :beforeId)
            ORDER BY p.createdAt DESC, p.id DESC
            """)
    List<Post> findFeedPage(@Param("before") Instant before, @Param("beforeId") UUID beforeId, Pageable page);

    @Query("""
            SELECT p FROM Post p
            LEFT JOIN FETCH p.author
            JOIN FETCH p.subreddit s
            WHERE s.name = :name
              AND p.deletedAt IS NULL
              AND (p.createdAt, p.id) < (:before, :beforeId)
            ORDER BY p.createdAt DESC, p.id DESC
            """)
    List<Post> findSubredditFeedPage(@Param("name") String name, @Param("before") Instant before,
                                     @Param("beforeId") UUID beforeId, Pageable page);

    @Query("""
            SELECT p FROM Post p
            LEFT JOIN FETCH p.author
            LEFT JOIN FETCH p.subreddit
            WHERE p.id = :id
            """)
    Optional<Post> findByIdWithAuthorAndSubreddit(@Param("id") UUID id);

    boolean existsByIdAndDeletedAtIsNull(UUID id);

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
