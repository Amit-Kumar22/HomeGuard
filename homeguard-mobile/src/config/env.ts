import Constants from 'expo-constants';

const apiUrl: unknown = Constants.expoConfig?.extra?.apiUrl;

if (typeof apiUrl !== 'string') {
  throw new Error('API_URL is missing from the app configuration');
}

export const API_BASE_URL = `${apiUrl.replace(/\/$/, '')}/api/v1`;
