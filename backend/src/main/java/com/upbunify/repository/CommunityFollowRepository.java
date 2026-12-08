package com.upbunify.repository;

import com.upbunify.model.CommunityFollow;
import com.upbunify.model.CommunityFollowId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface CommunityFollowRepository extends JpaRepository<CommunityFollow, CommunityFollowId> {

    // Un singur INSERT: două click-uri pe Follow (sau două taburi) nu dau eroare de cheie duplicată.
    @Modifying
    @Query(value = """
            INSERT INTO community_follows (community_id, account_id, created_at)
            VALUES (:communityId, :accountId, now())
            ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    void follow(@Param("communityId") UUID communityId, @Param("accountId") Long accountId);

    @Modifying
    @Query("DELETE FROM CommunityFollow f WHERE f.community.id = :communityId AND f.account.id = :accountId")
    void unfollow(@Param("communityId") UUID communityId, @Param("accountId") Long accountId);

    @Query("SELECT f.community.id, COUNT(f) FROM CommunityFollow f WHERE f.community.id IN :ids GROUP BY f.community.id")
    List<Object[]> countByCommunityIds(@Param("ids") Collection<UUID> ids);

    @Query("SELECT f.community.id FROM CommunityFollow f WHERE f.account.username = :username AND f.community.id IN :ids")
    List<UUID> findFollowedAmong(@Param("username") String username, @Param("ids") Collection<UUID> ids);

    /** Ștergerea contului: nu mai urmărește nimic, deci nu mai apare în numărul de urmăritori. */
    @Modifying
    @Query("DELETE FROM CommunityFollow f WHERE f.account.id = :accountId")
    void deleteAllForAccount(@Param("accountId") Long accountId);
}
