package com.homeguard.common.error;

import java.time.Instant;
import java.util.List;

import org.slf4j.MDC;

import com.homeguard.common.web.TraceIdFilter;

public record ApiError(ErrorCode code, String message, List<FieldError> fieldErrors, String traceId,
		Instant timestamp) {

	public record FieldError(String field, String message) {
	}

	public static ApiError of(ErrorCode code, String message) {
		return of(code, message, List.of());
	}

	public static ApiError of(ErrorCode code, String message, List<FieldError> fieldErrors) {
		return new ApiError(code, message, fieldErrors, MDC.get(TraceIdFilter.MDC_KEY), Instant.now());
	}

}
