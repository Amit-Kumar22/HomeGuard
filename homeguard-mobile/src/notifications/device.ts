import * as Application from 'expo-application';
import * as Device from 'expo-device';
import * as Notifications from 'expo-notifications';

import { request } from '../services/api';
import { installationId } from '../services/installation';

let latestToken: string | null = null;

async function currentToken(): Promise<string | null> {
  try {
    const { granted } = await Notifications.getPermissionsAsync();
    return granted ? String((await Notifications.getDevicePushTokenAsync()).data) : null;
  } catch (error) {
    // Google Play services or the Firebase configuration may be missing.
    console.warn('No push token', error);
    return null;
  }
}

async function send(fcmToken: string | null): Promise<void> {
  latestToken = fcmToken;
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

/**
 * Tells the server about this phone. Without a push token the phone still rings for its own
 * reminders, but cannot receive family alerts.
 */
export async function registerDevice(): Promise<void> {
  await send(await currentToken());
}

/**
 * Reports a token that Firebase replaced while the app runs. Asking for the token also calls this
 * listener, so it must never ask again, and must ignore the token it already knows.
 */
export function watchPushToken(): { remove: () => void } {
  return Notifications.addPushTokenListener(({ data }) => {
    const token = String(data);
    if (token !== latestToken) void send(token).catch(() => undefined);
  });
}
