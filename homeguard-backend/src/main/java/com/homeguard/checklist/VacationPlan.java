package com.homeguard.checklist;

import java.time.Instant;
import java.time.LocalDate;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.homeguard.common.persistence.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "vacation_plans")
class VacationPlan extends BaseEntity {

	@Column(name = "session_id")
	private Long sessionId;

	@Column(name = "departure_date")
	private LocalDate departureDate;

	@Column(name = "return_date")
	private LocalDate returnDate;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private VacationStatus status;

	@Column(name = "confirmed_at")
	private Instant confirmedAt;

	protected VacationPlan() {
	}

	VacationPlan(Long sessionId, LocalDate departureDate, LocalDate returnDate, VacationStatus status) {
		this.sessionId = sessionId;
		this.departureDate = departureDate;
		this.returnDate = returnDate;
		this.status = status;
	}

	void confirm(Instant now) {
		status = VacationStatus.CONFIRMED;
		confirmedAt = now;
	}

	void end() {
		status = VacationStatus.ENDED;
	}

	Long getSessionId() {
		return sessionId;
	}

	LocalDate getDepartureDate() {
		return departureDate;
	}

	LocalDate getReturnDate() {
		return returnDate;
	}

	VacationStatus getStatus() {
		return status;
	}

	Instant getConfirmedAt() {
		return confirmedAt;
	}

}
