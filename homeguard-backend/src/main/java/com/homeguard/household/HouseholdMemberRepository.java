package com.homeguard.household;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

interface HouseholdMemberRepository extends JpaRepository<HouseholdMember, Long> {

	@EntityGraph(attributePaths = { "household", "user" })
	Optional<HouseholdMember> findByHouseholdIdAndUserId(Long householdId, Long userId);

	@EntityGraph(attributePaths = "user")
	List<HouseholdMember> findByHouseholdIdOrderByJoinedAt(Long householdId);

	@EntityGraph(attributePaths = "household")
	List<HouseholdMember> findByUserIdOrderByJoinedAt(Long userId);

	boolean existsByHouseholdIdAndUserId(Long householdId, Long userId);

	long countByHouseholdIdAndRole(Long householdId, HouseholdRole role);

}
