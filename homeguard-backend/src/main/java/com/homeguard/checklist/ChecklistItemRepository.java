package com.homeguard.checklist;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ChecklistItemRepository extends JpaRepository<ChecklistItem, Long> {

	/** Built-in items plus the ones this household added. */
	@Query("""
			select i from ChecklistItem i where i.checklistId in :checklistIds and i.active = true
			and (i.householdId is null or i.householdId = :householdId) order by i.position, i.id""")
	List<ChecklistItem> findVisible(Collection<Long> checklistIds, Long householdId);

}
