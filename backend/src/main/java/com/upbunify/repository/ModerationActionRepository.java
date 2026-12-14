package com.upbunify.repository;

import com.upbunify.model.ModerationAction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/** Jurnalul moderatorilor; citirea lui (pagina /mod) vine în blocul 3. */
@Repository
public interface ModerationActionRepository extends JpaRepository<ModerationAction, Long> {
}
