package com.homeguard.reminders;

import java.time.Clock;
import java.util.List;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.homeguard.activities.ActivityRepository;

@Component
class EscalationJob {

	private static final Logger log = LoggerFactory.getLogger(EscalationJob.class);

	private final ActivityRepository activities;

	private final ReminderDeliveryRepository deliveries;

	private final EscalationService escalations;

	private final Clock clock;

	EscalationJob(ActivityRepository activities, ReminderDeliveryRepository deliveries, EscalationService escalations,
			Clock clock) {
		this.activities = activities;
		this.deliveries = deliveries;
		this.escalations = escalations;
		this.clock = clock;
	}

	@Scheduled(fixedDelayString = "${homeguard.jobs.interval}", initialDelayString = "${homeguard.jobs.interval}")
	void run() {
		each(activities.findDueForEscalation(clock.instant()), escalations::queue);
		each(deliveries.findDue(clock.instant()), escalations::send);
	}

	/** Each id has its own transaction, so one failure does not hold back the rest. */
	private static void each(List<Long> ids, Consumer<Long> work) {
		for (Long id : ids) {
			try {
				work.accept(id);
			}
			catch (RuntimeException ex) {
				log.error("Escalation work failed for id {}", id, ex);
			}
		}
	}

}
