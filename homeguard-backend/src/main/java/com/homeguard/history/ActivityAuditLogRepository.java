package com.homeguard.history;

import org.springframework.data.jpa.repository.JpaRepository;

interface ActivityAuditLogRepository extends JpaRepository<ActivityAuditLog, Long> {

}
