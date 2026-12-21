import * as SecureStore from 'expo-secure-store';

export interface User {
  id: number;
  name: string;
  email: string | null;
  mobile: string | null;
  timezone: string;
}

export interface Session {
  user: User;
  accessToken: string;
  accessTokenExpiresAt: string;
  refreshToken: string;
}

const KEY = 'homeguard.session';

let cached: Session | null | undefined;

/** Tokens are kept only in SecureStore, which encrypts them with the Android Keystore. */
export async function loadSession(): Promise<Session | null> {
  if (cached === undefined) {
    try {
      const stored = await SecureStore.getItemAsync(KEY);
      cached = stored ? (JSON.parse(stored) as Session) : null;
    } catch {
      // The Keystore key can be lost, for example after a restore. Signing in again fixes it.
      cached = null;
    }
  }
  return cached;
}

export async function saveSession(session: Session): Promise<void> {
  cached = session;
  await SecureStore.setItemAsync(KEY, JSON.stringify(session));
}

export async function clearSession(): Promise<void> {
  cached = null;
  await SecureStore.deleteItemAsync(KEY);
}
