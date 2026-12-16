package com.upbunify.repository;

import com.upbunify.model.ModerationAction;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Jurnalul moderatorilor, doar adăugare. */
@Repository
public interface ModerationActionRepository extends JpaRepository<ModerationAction, Long> {

    /** O pagină din jurnalul facultății, mai vechi decât id-ul before, cele mai noi primele (indexul din V15). */
    @Query("""
            SELECT a FROM ModerationAction a
            LEFT JOIN FETCH a.actor
            LEFT JOIN FETCH a.post p LEFT JOIN FETCH p.subreddit
            LEFT JOIN FETCH a.comment c LEFT JOIN FETCH c.post cp LEFT JOIN FETCH cp.subreddit
            WHERE a.faculty.id = :facultyId AND a.id < :before
            ORDER BY a.id DESC
            """)
    List<ModerationAction> findLog(@Param("facultyId") Short facultyId, @Param("before") long before, Pageable page);
}
