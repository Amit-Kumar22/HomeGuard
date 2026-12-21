package com.homeguard.checklist;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface VacationPlanRepository extends JpaRepository<VacationPlan, Long> {

	@Query("""
			select v from VacationPlan v join ChecklistSession s on s.id = v.sessionId
			where s.householdId = :householdId and v.status <> ENDED order by v.id desc limit 1""")
	Optional<VacationPlan> findCurrent(Long householdId);

}
