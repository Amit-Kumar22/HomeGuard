package com.homeguard.common.web;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.homeguard.common.error.ApiException;
import com.homeguard.common.error.ErrorCode;

/** Fixed-window limits kept in memory, which is enough for a single server instance. */
@Component
public class RateLimiter {

	private record Window(Instant endsAt, int count) {
	}

	private final Map<String, Window> windows = new ConcurrentHashMap<>();

	private final Clock clock;

	RateLimiter(Clock clock) {
		this.clock = clock;
	}

	public void check(String key, int limit, Duration period) {
		Instant now = clock.instant();
		Window window = windows.compute(key,
				(k, w) -> w == null || !now.isBefore(w.endsAt()) ? new Window(now.plus(period), 1)
						: new Window(w.endsAt(), w.count() + 1));
		if (window.count() > limit) {
			throw new ApiException(ErrorCode.RATE_LIMITED, "Too many attempts. Please wait and try again");
		}
	}

	@Scheduled(fixedDelay = 60_000)
	void removeEndedWindows() {
		Instant now = clock.instant();
		windows.values().removeIf(w -> !now.isBefore(w.endsAt()));
	}

	public void reset() {
		windows.clear();
	}

}
