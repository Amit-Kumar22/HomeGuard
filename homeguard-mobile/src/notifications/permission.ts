import * as Notifications from 'expo-notifications';

import { queryClient } from '../state/queryClient';

/** Shows Android's question if it may still be shown. Never fails, so a timer can always start. */
export async function askForNotifications(): Promise<boolean> {
  try {
    if ((await Notifications.getPermissionsAsync()).granted) return true;
    const { granted } = await Notifications.requestPermissionsAsync();
    void queryClient.invalidateQueries({ queryKey: ['health'] });
    return granted;
  } catch {
    return false;
  }
}
