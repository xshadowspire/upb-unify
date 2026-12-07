package com.upbunify.repository;

import com.upbunify.model.FacultyModerator;
import com.upbunify.model.FacultyModeratorId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FacultyModeratorRepository extends JpaRepository<FacultyModerator, FacultyModeratorId> {

    boolean existsByFaculty_IdAndAccount_Id(Short facultyId, Long accountId);

    @Query("SELECT m.faculty.code FROM FacultyModerator m WHERE m.account.id = :accountId ORDER BY m.faculty.id")
    List<String> findFacultyCodesByAccountId(@Param("accountId") Long accountId);

    // Pentru pagina de admin: facultatea și contul în aceeași interogare (open-in-view e oprit).
    @Query("""
            SELECT m FROM FacultyModerator m
            JOIN FETCH m.faculty
            JOIN FETCH m.account
            ORDER BY m.faculty.id, m.account.username
            """)
    List<FacultyModerator> findAllWithFacultyAndAccount();

    @Modifying
    @Query("DELETE FROM FacultyModerator m WHERE m.faculty.id = :facultyId AND m.account.id = :accountId")
    int deleteByFacultyIdAndAccountId(@Param("facultyId") Short facultyId, @Param("accountId") Long accountId);

    @Modifying
    @Query("DELETE FROM FacultyModerator m WHERE m.account.id = :accountId")
    void deleteAllForAccount(@Param("accountId") Long accountId);
}
