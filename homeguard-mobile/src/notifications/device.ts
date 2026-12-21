import * as Application from 'expo-application';
import * as Device from 'expo-device';
import * as Notifications from 'expo-notifications';

import { request } from '../services/api';
import { installationId } from '../services/installation';

/**
 * Tells the server about this phone. Without a push token the phone still rings for its own
 * reminders, but cannot receive family alerts.
 */
export async function registerDevice(): Promise<void> {
  let fcmToken: string | null = null;
  try {
    const { granted } = await Notifications.getPermissionsAsync();
    if (granted) fcmToken = String((await Notifications.getDevicePushTokenAsync()).data);
  } catch (error) {
    // Google Play services or the Firebase configuration may be missing.
    console.warn('No push token', error);
  }
  await request({
    method: 'POST',
    url: '/devices/register',
    data: {
      installationId: installationId(),
      fcmToken,
      model: Device.modelName,
      appVersion: Application.nativeApplicationVersion,
    },
  });
}
