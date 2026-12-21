package com.homeguard.invitations;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

interface InvitationRepository extends JpaRepository<Invitation, Long> {

	/** Locked so a single-use code cannot be redeemed twice at the same moment. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Invitation> findByCodeHash(String codeHash);

	Optional<Invitation> findByIdAndHouseholdId(Long id, Long householdId);

	List<Invitation> findByHouseholdIdOrderByIdDesc(Long householdId);

}
