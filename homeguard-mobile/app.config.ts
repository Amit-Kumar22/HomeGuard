import type { ExpoConfig } from 'expo/config';

const apiUrl = process.env.API_URL;
if (!apiUrl) {
  throw new Error('Set API_URL, for example in .env.local (see .env.example)');
}
const allowsHttp = apiUrl.startsWith('http://');
if (allowsHttp && process.env.EAS_BUILD_PROFILE === 'production') {
  throw new Error('Production builds need an https API_URL');
}

const config: ExpoConfig = {
  name: 'HomeGuard',
  slug: 'homeguard',
  version: '1.0.0',
  orientation: 'portrait',
  icon: './assets/icon.png',
  userInterfaceStyle: 'automatic',
  scheme: 'homeguard',
  platforms: ['android'],
  android: {
    // Permanent: changing it makes a different app that cannot update the installed one.
    package: 'com.amitkumar.homeguard',
    versionCode: 1,
    allowBackup: false,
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
    ],
  },
  plugins: [
    'expo-secure-store',
    'expo-sqlite',
    'expo-localization',
    '@react-native-community/datetimepicker',
    ['expo-notifications', { color: '#0F766E', defaultChannel: 'family-alerts' }],
    ['expo-build-properties', { android: { usesCleartextTraffic: allowsHttp } }],
  ],
  extra: { apiUrl },
};

export default config;
