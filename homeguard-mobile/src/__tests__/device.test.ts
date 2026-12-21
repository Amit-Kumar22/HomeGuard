import * as Notifications from 'expo-notifications';

import { registerDevice, watchPushToken } from '../notifications/device';
import { request } from '../services/api';

type MockListener = (event: { data: string }) => void;

jest.mock('../services/api', () => ({ request: jest.fn(async () => undefined) }));
jest.mock('../services/installation', () => ({ installationId: () => 'phone-1' }));
jest.mock('expo-device', () => ({ modelName: 'Test phone' }));
jest.mock('expo-application', () => ({ nativeApplicationVersion: '1.0.0' }));
jest.mock('expo-notifications', () => {
  const listeners = new Set<MockListener>();
  const emit = (data: string) => listeners.forEach((listener) => listener({ data }));
  return {
    __emit: emit,
    getPermissionsAsync: async () => ({ granted: true }),
    // Like the real library: asking for the token also calls the listeners.
    getDevicePushTokenAsync: jest.fn(async () => {
      emit('token-1');
      return { data: 'token-1' };
    }),
    addPushTokenListener: (listener: MockListener) => {
      listeners.add(listener);
      return { remove: () => listeners.delete(listener) };
    },
  };
});

const { __emit: emit } = Notifications as unknown as { __emit: (token: string) => void };
const settle = () => new Promise((resolve) => setTimeout(resolve, 50));

test('registering does not start an endless loop, and a replaced token is sent once', async () => {
  const watcher = watchPushToken();
  await registerDevice();
  await settle();
  expect(Notifications.getDevicePushTokenAsync).toHaveBeenCalledTimes(1);
  expect(jest.mocked(request).mock.calls.length).toBeLessThanOrEqual(2);

  jest.mocked(request).mockClear();
  emit('token-1');
  emit('token-2');
  emit('token-2');
  await settle();
  expect(request).toHaveBeenCalledTimes(1);
  expect(request).toHaveBeenCalledWith(expect.objectContaining({ data: expect.objectContaining({ fcmToken: 'token-2' }) }));
  watcher.remove();
});
