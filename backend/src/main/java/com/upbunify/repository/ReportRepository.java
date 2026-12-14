package com.upbunify.repository;

import com.upbunify.model.Report;
import com.upbunify.model.ReportStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.UUID;

@Repository
public interface ReportRepository extends JpaRepository<Report, Long> {

    boolean existsByReporter_IdAndPost_Id(Long reporterId, UUID postId);

    boolean existsByReporter_IdAndComment_Id(Long reporterId, UUID commentId);

    /** Pragul de ascundere automată numără doar raportorii cu conturi făcute înainte de {@code createdBefore}. */
    long countByPost_IdAndStatusAndReporter_CreatedAtBefore(UUID postId, ReportStatus status, LocalDateTime createdBefore);

    long countByComment_IdAndStatusAndReporter_CreatedAtBefore(UUID commentId, ReportStatus status,
                                                               LocalDateTime createdBefore);

    /** Decizia moderatorului închide rapoartele deschise ale țintei: RESOLVED la ascundere sau scoatere, DISMISSED la restaurare. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Report r SET r.status = :to WHERE r.post.id = :postId AND r.status = com.upbunify.model.ReportStatus.OPEN")
    int closeOpenForPost(@Param("postId") UUID postId, @Param("to") ReportStatus to);

    @Modifying(flushAutomatically = true)
    @Query("UPDATE Report r SET r.status = :to WHERE r.comment.id = :commentId AND r.status = com.upbunify.model.ReportStatus.OPEN")
    int closeOpenForComment(@Param("commentId") UUID commentId, @Param("to") ReportStatus to);
}
