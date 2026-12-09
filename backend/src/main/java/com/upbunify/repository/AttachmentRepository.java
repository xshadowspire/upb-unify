package com.upbunify.repository;

import com.upbunify.model.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {

    List<Attachment> findByPostIdInOrderByCreatedAtAsc(Collection<UUID> postIds);

    /**
     * Leagă de postare fișierele urcate de autor și încă nefolosite, într-un singur UPDATE: dacă două postări
     * cer același fișier, doar una îl primește. Întoarce câte a legat. Golește apoi contextul JPA: un Attachment
     * citit înainte în aceeași tranzacție ar rămâne cu postId gol.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Attachment a SET a.postId = :postId WHERE a.id IN :ids AND a.ownerId = :ownerId AND a.postId IS NULL")
    int linkToPost(@Param("postId") UUID postId, @Param("ids") Collection<UUID> ids, @Param("ownerId") Long ownerId);

    @Query("SELECT COALESCE(SUM(a.sizeBytes), 0) FROM Attachment a WHERE a.ownerId = :ownerId AND a.createdAt > :since")
    long sumSizeByOwnerSince(@Param("ownerId") Long ownerId, @Param("since") Instant since);

    @Query("SELECT COALESCE(SUM(a.sizeBytes), 0) FROM Attachment a")
    long sumSize();

    // DELETE ... RETURNING: rândurile și cheile lor într-un singur pas, ca un fișier legat chiar atunci să nu fie șters.
    @Query(value = "DELETE FROM attachments WHERE post_id = :postId RETURNING object_key", nativeQuery = true)
    List<String> deleteByPostIdReturningKeys(@Param("postId") UUID postId);

    @Query(value = "DELETE FROM attachments WHERE owner_id = :ownerId RETURNING object_key", nativeQuery = true)
    List<String> deleteByOwnerIdReturningKeys(@Param("ownerId") Long ownerId);

    @Query(value = "DELETE FROM attachments WHERE post_id IS NULL AND created_at < :before RETURNING object_key",
            nativeQuery = true)
    List<String> deleteUnusedReturningKeys(@Param("before") Instant before);
}
