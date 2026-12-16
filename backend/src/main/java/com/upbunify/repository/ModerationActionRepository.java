package com.upbunify.repository;

import com.upbunify.model.ModerationAction;
import com.upbunify.model.ModerationActionType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

/** Jurnalul moderatorilor, doar adăugare. */
@Repository
public interface ModerationActionRepository extends JpaRepository<ModerationAction, Long> {

    /**
     * O pagină din jurnalul facultății, mai vechi decât id-ul before, cele mai noi primele (indexul din V15). Doar
     * deciziile pe conținut: cele ale adminului pe conturi apar numai în Audit.
     */
    @Query("""
            SELECT a FROM ModerationAction a
            LEFT JOIN FETCH a.actor
            LEFT JOIN FETCH a.faculty
            LEFT JOIN FETCH a.post p LEFT JOIN FETCH p.subreddit
            LEFT JOIN FETCH a.comment c LEFT JOIN FETCH c.post cp LEFT JOIN FETCH cp.subreddit
            WHERE a.faculty.id = :facultyId AND a.account IS NULL AND a.id < :before
            ORDER BY a.id DESC
            """)
    List<ModerationAction> findLog(@Param("facultyId") Short facultyId, @Param("before") long before, Pageable page);

    /**
     * Tot jurnalul, pentru /admin → Audit; un filtru null nu filtrează. actor e numele de cont, cu litere mici. from și
     * to nu pot fi null: Postgres nu știe ce tip are un parametru dată null.
     */
    @Query("""
            SELECT a FROM ModerationAction a
            LEFT JOIN FETCH a.actor ac
            LEFT JOIN FETCH a.faculty
            LEFT JOIN FETCH a.account
            LEFT JOIN FETCH a.post p LEFT JOIN FETCH p.subreddit
            LEFT JOIN FETCH a.comment c LEFT JOIN FETCH c.post cp LEFT JOIN FETCH cp.subreddit
            WHERE a.id < :before
              AND (:actor IS NULL OR LOWER(ac.username) = :actor)
              AND (:action IS NULL OR a.action = :action)
              AND (:facultyId IS NULL OR a.faculty.id = :facultyId)
              AND a.createdAt >= :from AND a.createdAt < :to
            ORDER BY a.id DESC
            """)
    List<ModerationAction> findAudit(@Param("actor") String actor, @Param("action") ModerationActionType action,
                                     @Param("facultyId") Short facultyId, @Param("from") Instant from,
                                     @Param("to") Instant to, @Param("before") long before, Pageable page);
}
