package com.upbunify.repository;

import com.upbunify.model.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {

    // Facultatea vine în același SELECT: altfel Hibernate face încă o interogare pentru ea (relația e eager).
    @Query("SELECT a FROM Account a LEFT JOIN FETCH a.faculty WHERE a.username = :username")
    Optional<Account> findByUsername(@Param("username") String username);

    // lower(), nu IgnoreCase-ul derivat (upper): așa folosește indexul accounts_username_lower_key (V3),
    // iar filtrul JWT face căutarea la fiecare cerere.
    @Query("SELECT a FROM Account a LEFT JOIN FETCH a.faculty WHERE lower(a.username) = lower(:username)")
    Optional<Account> findByUsernameIgnoreCase(@Param("username") String username);

    @Query("SELECT a.id FROM Account a WHERE a.username = :username")
    Optional<Long> findIdByUsername(@Param("username") String username);

    boolean existsByUsername(String username);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmail(String email);

    // Emailurile se salvează cu litere mici (V3), deci căutarea exactă folosește indexul unic.
    Optional<Account> findByEmail(String email);

    void deleteByUsername(String username);
}
