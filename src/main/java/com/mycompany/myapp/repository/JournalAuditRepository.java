package com.mycompany.myapp.repository;

import com.mycompany.myapp.domain.JournalAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/** Spring Data repository for immutable audit entries. */
@Repository
public interface JournalAuditRepository extends JpaRepository<JournalAudit, Long> {}
