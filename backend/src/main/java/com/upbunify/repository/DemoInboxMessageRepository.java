package com.upbunify.repository;

import com.upbunify.model.DemoInboxMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DemoInboxMessageRepository extends JpaRepository<DemoInboxMessage, Long> {

    List<DemoInboxMessage> findByRequestIdOrderByIdDesc(UUID requestId);
}
