package com.homeguard.checklist;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface ChecklistResponseRepository extends JpaRepository<ChecklistResponse, Long> {

	List<ChecklistResponse> findBySessionIdInOrderById(Collection<Long> sessionIds);

}
