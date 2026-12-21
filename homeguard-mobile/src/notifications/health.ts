import { useQuery } from '@tanstack/react-query';
import * as Application from 'expo-application';
import * as Battery from 'expo-battery';
import * as IntentLauncher from 'expo-intent-launcher';
import * as Notifications from 'expo-notifications';
import { Linking } from 'react-native';

import { CHANNELS } from './alarms';

export interface HealthItem {
  key: string;
  ok: boolean;
  title: string;
  problem: string;
  fix: () => Promise<unknown>;
}

async function askForNotifications(): Promise<void> {
  const result = await Notifications.requestPermissionsAsync();
  if (!result.granted) await Linking.openSettings();
}

/** Everything Android lets us check that could keep a reminder from ringing. */
async function checkHealth(): Promise<HealthItem[]> {
  const [permission, exact, optimized, urgent, normal] = await Promise.all([
    Notifications.getPermissionsAsync(),
    Notifications.getExactAlarmPermissionsAsync(),
    Battery.isBatteryOptimizationEnabledAsync(),
    Notifications.getNotificationChannelAsync(CHANNELS.urgent),
    Notifications.getNotificationChannelAsync(CHANNELS.normal),
  ]);
  const channelsOn = [urgent, normal].every(
    (channel) => !channel || channel.importance >= Notifications.AndroidImportance.DEFAULT,
  );
  return [
    {
      key: 'permission',
      ok: permission.granted,
      title: 'Notifications allowed',
      problem: 'Without this, no reminder can appear.',
      fix: askForNotifications,
    },
    {
      key: 'exact',
      ok: exact.granted,
      title: 'Exact alarms allowed',
      problem: 'Reminders may arrive late.',
      fix: Notifications.requestExactAlarmPermissionsAsync,
    },
    {
      key: 'channels',
      ok: channelsOn,
      title: 'Reminder sound is on',
      problem: 'A reminder category is silenced or turned off.',
      fix: () =>
        IntentLauncher.startActivityAsync(IntentLauncher.ActivityAction.APP_NOTIFICATION_SETTINGS, {
          extra: { 'android.provider.extra.APP_PACKAGE': Application.applicationId },
        }),
    },
    {
      key: 'battery',
      ok: !optimized,
      title: 'Battery saving is off for HomeGuard',
      problem: 'Your phone may delay family alerts. Find HomeGuard in the list and choose "Don\'t optimise".',
      fix: () =>
        IntentLauncher.startActivityAsync(IntentLauncher.ActivityAction.IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
    },
  ];
}

export function useHealth() {
  return useQuery({ queryKey: ['health'], queryFn: checkHealth, networkMode: 'always', staleTime: 0 });
}
