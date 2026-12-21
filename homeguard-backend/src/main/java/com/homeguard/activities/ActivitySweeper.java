package com.homeguard.activities;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class ActivitySweeper {

	private static final Logger log = LoggerFactory.getLogger(ActivitySweeper.class);

	private final ActivityRepository activities;

	private final ActivityService service;

	private final Clock clock;

	ActivitySweeper(ActivityRepository activities, ActivityService service, Clock clock) {
		this.activities = activities;
		this.service = service;
		this.clock = clock;
	}

	/** One transaction per activity, so a failure affects only that one. */
	@Scheduled(fixedDelayString = "${homeguard.jobs.interval}", initialDelayString = "${homeguard.jobs.interval}")
	void run() {
		for (Long id : activities.findDueForSweep(clock.instant())) {
			try {
				service.sweep(id);
			}
			catch (RuntimeException ex) {
				log.error("Could not update due activity {}", id, ex);
			}
		}
	}

}
