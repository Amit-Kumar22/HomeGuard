package com.homeguard.activities;

record TemplateResponse(Long id, String code, String title, int defaultIntervalMin, ActivityPriority priority) {

	static TemplateResponse from(ActivityTemplate t) {
		return new TemplateResponse(t.getId(), t.getCode(), t.getTitle(), t.getDefaultIntervalMin(), t.getPriority());
	}

}
