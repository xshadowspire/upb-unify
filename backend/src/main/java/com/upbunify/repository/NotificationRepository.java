package com.upbunify.repository;

import com.upbunify.model.Notification;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /**
     * O pagină din notificările unui cont, mai vechi decât id-ul before, cele mai noi primele. Cele despre o
     * postare sau un comentariu șters nu mai apar (și nici nu se numără la necitite), nici cele despre conținut
     * ascuns sau scos, în afară de CONTENT_MODERATED și REPORT_RESOLVED, care spun tocmai asta autorului și raportorului.
     */
    @Query("""
            SELECT n FROM Notification n
            LEFT JOIN FETCH n.actor
            LEFT JOIN FETCH n.post p
            LEFT JOIN FETCH p.subreddit
            LEFT JOIN FETCH n.faculty
            LEFT JOIN FETCH n.moderationAction
            LEFT JOIN n.comment c
            WHERE n.recipient.id = :recipientId AND n.id < :before
              AND (p IS NULL OR p.deletedAt IS NULL) AND (c IS NULL OR c.deletedAt IS NULL)
              AND (n.type IN (com.upbunify.model.NotificationType.CONTENT_MODERATED,
                              com.upbunify.model.NotificationType.REPORT_RESOLVED)
                   OR ((p IS NULL OR p.status = com.upbunify.model.ContentStatus.PUBLISHED)
                       AND (c IS NULL OR c.status = com.upbunify.model.ContentStatus.PUBLISHED)))
            ORDER BY n.id DESC
            """)
    List<Notification> findPage(@Param("recipientId") Long recipientId, @Param("before") long before, Pageable page);

    @Query("""
            SELECT COUNT(n) FROM Notification n
            LEFT JOIN n.post p
            LEFT JOIN n.comment c
            WHERE n.recipient.id = :recipientId AND n.readAt IS NULL
              AND (p IS NULL OR p.deletedAt IS NULL) AND (c IS NULL OR c.deletedAt IS NULL)
              AND (n.type IN (com.upbunify.model.NotificationType.CONTENT_MODERATED,
                              com.upbunify.model.NotificationType.REPORT_RESOLVED)
                   OR ((p IS NULL OR p.status = com.upbunify.model.ContentStatus.PUBLISHED)
                       AND (c IS NULL OR c.status = com.upbunify.model.ContentStatus.PUBLISHED)))
            """)
    long countUnread(@Param("recipientId") Long recipientId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Notification n SET n.readAt = :now WHERE n.recipient.id = :recipientId AND n.readAt IS NULL AND n.id IN :ids")
    int markRead(@Param("recipientId") Long recipientId, @Param("ids") Collection<Long> ids, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Notification n SET n.readAt = :now WHERE n.recipient.id = :recipientId AND n.readAt IS NULL")
    int markAllRead(@Param("recipientId") Long recipientId, @Param("now") Instant now);

    /**
     * Un anunț, cu un singur INSERT ... SELECT: fiecare student verificat al facultății facultyId (0 = nicio
     * facultate, adică o sub-comunitate) și fiecare urmăritor al comunității, fără autor și fără conturile șterse.
     */
    // shortcut: fan-out la scriere, câte un rând per student; ajunge pentru un demo, la mii de anunțuri pe zi s-ar
    // trece la fan-out la citire (architecture §8.3).
    @Modifying(flushAutomatically = true)
    @Query(value = """
            INSERT INTO notifications (recipient_id, type, actor_id, post_id)
            SELECT a.id, 'NEW_ANNOUNCEMENT', :authorId, :postId FROM accounts a
            WHERE a.id <> :authorId AND NOT a.deleted AND a.email_verified_at IS NOT NULL
              AND (a.faculty_id = :facultyId
                   OR EXISTS (SELECT 1 FROM community_follows f WHERE f.community_id = :communityId AND f.account_id = a.id))
            """, nativeQuery = true)
    int insertAnnouncement(@Param("postId") UUID postId, @Param("authorId") long authorId,
                           @Param("communityId") UUID communityId, @Param("facultyId") short facultyId);

    /** La ștergerea contului: notificările lui pleacă (cele în care e actor rămân, fără numele lui). */
    @Modifying
    @Query("DELETE FROM Notification n WHERE n.recipient.id = :recipientId")
    int deleteAllForRecipient(@Param("recipientId") Long recipientId);
}
