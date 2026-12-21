package com.homeguard.household;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

interface HouseholdRepository extends JpaRepository<Household, Long> {

	/** Serialises membership changes so two requests cannot both remove the last owner. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select h from Household h where h.id = :id")
	Optional<Household> findLocked(Long id);

}
