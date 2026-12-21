package com.homeguard.checklist;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ChecklistRepository extends JpaRepository<Checklist, Long> {

	@Query("""
			select c from Checklist c
			where c.active = true and (c.householdId is null or c.householdId = :householdId) order by c.id""")
	List<Checklist> findVisible(Long householdId);

	@Query("""
			select c from Checklist c where c.id = :id and c.active = true
			and (c.householdId is null or c.householdId = :householdId)""")
	Optional<Checklist> findVisible(Long id, Long householdId);

	Optional<Checklist> findFirstByTypeAndHouseholdIdIsNull(ChecklistType type);

}
