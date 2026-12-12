package com.setu.repo;

import com.setu.domain.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    List<AuditLog> findTop50ByVoterIdOrderByAtDesc(Long voterId);
    List<AuditLog> findTop100ByOrderByAtDesc();
}
