package com.homeguard.activities;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ActivityTemplateRepository extends JpaRepository<ActivityTemplate, Long> {

	@Query("""
			select t from ActivityTemplate t
			where t.active = true and (t.householdId is null or t.householdId = :householdId) order by t.id""")
	List<ActivityTemplate> findVisible(Long householdId);

	@Query("""
			select t from ActivityTemplate t where t.id = :id and t.active = true
			and (t.householdId is null or t.householdId = :householdId)""")
	Optional<ActivityTemplate> findVisible(Long id, Long householdId);

}
