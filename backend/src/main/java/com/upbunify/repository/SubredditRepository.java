package com.upbunify.repository;

import com.upbunify.model.Subreddit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SubredditRepository extends JpaRepository<Subreddit, UUID> {

    Optional<Subreddit> findByName(String name);

    void deleteByName(String name);

    boolean existsByName(String name);

    List<Subreddit> findByCreator_Username(String username);

    @Query("SELECT s FROM Subreddit s")
    List<SubredditSummary> findAllSummaries();

    /** Un singur UPDATE, ca două postări simultane să nu-și piardă una alteia incrementul. */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE Subreddit s SET s.postCount = s.postCount + :delta WHERE s.id = :id")
    void changePostCount(@Param("id") UUID id, @Param("delta") long delta);
}
