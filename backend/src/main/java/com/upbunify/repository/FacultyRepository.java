package com.upbunify.repository;

import com.upbunify.model.Faculty;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FacultyRepository extends JpaRepository<Faculty, Short> {

    // Domeniile într-o singură interogare: open-in-view e oprit, deci nu se pot încărca mai târziu.
    @Query("SELECT DISTINCT f FROM Faculty f LEFT JOIN FETCH f.domains ORDER BY f.id")
    List<Faculty> findAllWithDomains();

    @Query("SELECT f FROM Faculty f JOIN f.domains d WHERE d = :domain")
    Optional<Faculty> findByDomain(@Param("domain") String domain);

    // Codurile sunt cu majuscule (V11), dar adminul le poate scrie și cu litere mici (/admin/faculties/acs/...).
    Optional<Faculty> findByCodeIgnoreCase(String code);

    boolean existsBySlug(String slug);
}
