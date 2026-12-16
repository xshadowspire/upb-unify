package com.upbunify.repository;

import com.upbunify.model.Report;
import com.upbunify.model.ReportStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface ReportRepository extends JpaRepository<Report, Long> {

    boolean existsByReporter_IdAndPost_Id(Long reporterId, UUID postId);

    boolean existsByReporter_IdAndComment_Id(Long reporterId, UUID commentId);

    /** Pragul de ascundere automată numără doar raportorii cu conturi făcute înainte de {@code createdBefore}. */
    long countByPost_IdAndStatusAndReporter_CreatedAtBefore(UUID postId, ReportStatus status, LocalDateTime createdBefore);

    long countByComment_IdAndStatusAndReporter_CreatedAtBefore(UUID commentId, ReportStatus status,
                                                               LocalDateTime createdBefore);

    /** Rapoartele deschise ale țintei, pe care decizia moderatorului le închide; raportorii lor sunt notificați. */
    List<Report> findByPost_IdAndStatus(UUID postId, ReportStatus status);

    List<Report> findByComment_IdAndStatus(UUID commentId, ReportStatus status);

    /**
     * Coada facultății (userflow §8.2): rapoartele deschise, cu ținta, autorul și comunitatea ei încărcate odată.
     * Ce a șters între timp autorul nu mai apare: nu mai e nimic de decis.
     */
    @Query("""
            SELECT r FROM Report r
            LEFT JOIN FETCH r.post p LEFT JOIN FETCH p.author LEFT JOIN FETCH p.subreddit
            LEFT JOIN FETCH r.comment c LEFT JOIN FETCH c.author LEFT JOIN FETCH c.post cp LEFT JOIN FETCH cp.subreddit
            WHERE r.faculty.id = :facultyId AND r.status = com.upbunify.model.ReportStatus.OPEN
              AND (p IS NULL OR p.deletedAt IS NULL) AND (c IS NULL OR c.deletedAt IS NULL)
            ORDER BY r.id
            """)
    List<Report> findOpenForFaculty(@Param("facultyId") Short facultyId);
}
