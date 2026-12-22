import NetInfo from '@react-native-community/netinfo';
import { focusManager, onlineManager, QueryClientProvider } from '@tanstack/react-query';
import * as Notifications from 'expo-notifications';
import { StatusBar } from 'expo-status-bar';
import { useCallback, useEffect, useRef } from 'react';
import { AppState } from 'react-native';
import { SafeAreaProvider } from 'react-native-safe-area-context';

import { findActivity } from './features/activities/store';
import { openChecklist } from './features/checklists/api';
import { syncActivities } from './features/activities/sync';
import { navigationRef, RootNavigator } from './navigation/RootNavigator';
import { prepareNotifications, removeOldChannels, syncAlarms } from './notifications/alarms';
import { refreshChecklistAlarms, syncChecklistAlarms } from './notifications/checklistAlarms';
import { registerDevice, watchPushToken } from './notifications/device';
import { askForNotifications } from './notifications/permission';
import { handleAction, registerBackgroundTask } from './notifications/responses';
import { queryClient } from './state/queryClient';
import { useSession } from './state/session';

onlineManager.setEventListener((setOnline) =>
  NetInfo.addEventListener((state) => setOnline(state.isConnected ?? true)),
);

/** Opens the reminder that was tapped, once the navigator can show it. */
function openTapped(response: Notifications.NotificationResponse): boolean {
  if (response.actionIdentifier !== Notifications.DEFAULT_ACTION_IDENTIFIER) return true;
  const { clientId, checklistId } = response.notification.request.content.data ?? {};
  if (typeof clientId !== 'string' && typeof checklistId !== 'number') return true;
  const { status, householdId } = useSession.getState();
  if (!navigationRef.isReady() || status !== 'signedIn' || householdId === null) return false;
  if (typeof checklistId === 'number') {
    openChecklist(householdId, checklistId).then(
      (sessionId) => navigationRef.navigate('ChecklistSession', { sessionId }),
      () => navigationRef.navigate('Tabs', { screen: 'Checklists' }),
    );
    return true;
  }
  if (typeof clientId !== 'string') return true;
  // A family alert can arrive before this phone knows the activity. The next sync tries again.
  if (!findActivity(clientId)) return false;
  navigationRef.navigate('Activity', { clientId });
  return true;
}

function useReminders() {
  const { status, householdId, restore } = useSession();
  const waiting = useRef<Notifications.NotificationResponse | null>(null);

  const openWaiting = useCallback(() => {
    if (waiting.current && openTapped(waiting.current)) waiting.current = null;
  }, []);

  useEffect(() => {
    void restore();
    prepareNotifications()
      .then(registerBackgroundTask)
      .then(syncAlarms)
      .then(syncChecklistAlarms)
      .then(removeOldChannels)
      .catch((error: unknown) => console.warn('Notification setup failed', error));

    waiting.current = Notifications.getLastNotificationResponse();
    if (waiting.current) void handleAction(waiting.current);
    Notifications.clearLastNotificationResponse();

    const subscription = Notifications.addNotificationResponseReceivedListener((response) => {
      void handleAction(response);
      waiting.current = response;
      openWaiting();
    });
    return () => subscription.remove();
  }, [openWaiting, restore]);

  useEffect(() => {
    if (status !== 'signedIn' || householdId === null) return;
    const sync = () => void syncActivities(householdId).then(openWaiting, () => undefined);
    // Not on the 30-second timer: once when the app opens or comes back is enough.
    const checklists = () => void refreshChecklistAlarms(householdId).catch(() => undefined);
    // Asked right away, because a reminder set without permission stays silent.
    void askForNotifications()
      // Before the first sync, so the server knows which phone started a timer.
      .then(registerDevice)
      .catch(() => undefined)
      .then(() => {
        sync();
        checklists();
      });
    const token = watchPushToken();
    const network = NetInfo.addEventListener((state) => state.isConnected && sync());
    const appState = AppState.addEventListener('change', (state) => {
      focusManager.setFocused(state === 'active');
      if (state === 'active') {
        sync();
        checklists();
      }
    });
    // Family changes should appear while the app stays open.
    const timer = setInterval(() => AppState.currentState === 'active' && sync(), 30_000);
    return () => {
      token.remove();
      network();
      appState.remove();
      clearInterval(timer);
    };
  }, [status, householdId, openWaiting]);

  return openWaiting;
}

export default function App() {
  const openWaiting = useReminders();
  return (
    <SafeAreaProvider>
      <QueryClientProvider client={queryClient}>
        <StatusBar style="auto" />
        <RootNavigator onReady={openWaiting} />
      </QueryClientProvider>
    </SafeAreaProvider>
  );
}
