import * as Notifications from 'expo-notifications';
import { registerRootComponent } from 'expo';

import App from './src/App';
import { defineBackgroundTask } from './src/notifications/responses';

// Both must be set up before anything renders: the background task runs without a screen.
defineBackgroundTask();
Notifications.setNotificationHandler({
  handleNotification: async () => ({
    shouldShowBanner: true,
    shouldShowList: true,
    shouldPlaySound: true,
    shouldSetBadge: false,
  }),
});

registerRootComponent(App);
