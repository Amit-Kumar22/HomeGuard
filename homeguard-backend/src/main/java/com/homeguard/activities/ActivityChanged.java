package com.homeguard.activities;

/** Published when reminders already scheduled on a phone may be out of date. */
public record ActivityChanged(Long activityId, Long actorId) {

}
