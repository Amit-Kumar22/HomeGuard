import { existsSync, readdirSync } from 'node:fs';

import type { ExpoConfig } from 'expo/config';

import { version } from './package.json';

const apiUrl = process.env.API_URL;
if (!apiUrl) {
  throw new Error('Set API_URL, for example in .env.local (see .env.example)');
}
// Needed for family alerts. Kept out of Git, see documentation/LOCAL_SETUP.md.
const googleServicesFile = existsSync('./google-services.json') ? './google-services.json' : undefined;
const allowsHttp = apiUrl.startsWith('http://');
if (allowsHttp && process.env.EAS_BUILD_PROFILE === 'production') {
  throw new Error('Production builds need an https API_URL');
}

const config: ExpoConfig = {
  name: 'HomeGuard',
  slug: 'homeguard',
  version,
  orientation: 'portrait',
  icon: './assets/icon.png',
  userInterfaceStyle: 'automatic',
  scheme: 'homeguard',
  platforms: ['android'],
  android: {
    // Permanent: changing it makes a different app that cannot update the installed one.
    package: 'com.amitkumar.homeguard',
    versionCode: 3,
    allowBackup: false,
    googleServicesFile,
    adaptiveIcon: {
      backgroundColor: '#0F766E',
      foregroundImage: './assets/android-icon-foreground.png',
      monochromeImage: './assets/android-icon-monochrome.png',
    },
    permissions: [
      'android.permission.POST_NOTIFICATIONS',
      'android.permission.USE_EXACT_ALARM',
      'android.permission.SCHEDULE_EXACT_ALARM',
      'android.permission.VIBRATE',
      'android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS',
    ],
    // Added by libraries, but HomeGuard uses none of them.
    blockedPermissions: [
      'android.permission.SYSTEM_ALERT_WINDOW',
      'android.permission.READ_EXTERNAL_STORAGE',
      'android.permission.WRITE_EXTERNAL_STORAGE',
    ],
  },
  plugins: [
    'expo-secure-store',
    'expo-sqlite',
    'expo-localization',
    '@react-native-community/datetimepicker',
    [
      'expo-notifications',
      {
        icon: './assets/notification-icon.png',
        color: '#0F766E',
        defaultChannel: 'family-alerts',
        sounds: readdirSync('./assets/sounds')
          .filter((file) => file.endsWith('.mp3'))
          .map((file) => `./assets/sounds/${file}`),
      },
    ],
    ['expo-build-properties', { android: { usesCleartextTraffic: allowsHttp } }],
  ],
  extra: { apiUrl },
};

export default config;
