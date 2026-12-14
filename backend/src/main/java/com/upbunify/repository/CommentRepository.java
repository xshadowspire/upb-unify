package com.upbunify.repository;

import com.upbunify.model.Comment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CommentRepository extends JpaRepository<Comment, UUID> {

    @Query("""
            SELECT DISTINCT c FROM Comment c
            LEFT JOIN FETCH c.author
            LEFT JOIN FETCH c.post
            LEFT JOIN FETCH c.parentComment
            WHERE c.post.id = :postId
            ORDER BY c.createdAt ASC, c.id ASC
            """)
    List<Comment> findAllByPostIdWithDetails(@Param("postId") UUID postId);

    Optional<Comment> findByIdAndPost_Id(UUID id, UUID postId);

    /** Blocat până la commit, ca postarea în PostRepository.findByIdForUpdate. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Comment c WHERE c.id = :id")
    Optional<Comment> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            SELECT c.post.id, COUNT(c)
            FROM Comment c
            WHERE c.post.id IN :postIds
            GROUP BY c.post.id
            """)
    List<Object[]> countGroupedByPostIds(@Param("postIds") Collection<UUID> postIds);

    /** Ștergerea contului: comentariile lui apar ca [deleted], răspunsurile celorlalți rămân. */
    @Modifying
    @Query("UPDATE Comment c SET c.deletedAt = :now WHERE c.author.id = :authorId AND c.deletedAt IS NULL")
    void softDeleteByAuthorId(@Param("authorId") Long authorId, @Param("now") Instant now);
}
