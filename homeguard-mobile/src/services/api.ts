import axios, { type AxiosRequestConfig } from 'axios';

import { API_BASE_URL } from '../config/env';
import { ApiFailure, toApiFailure } from './errors';
import { clearSession, loadSession, saveSession, type Session } from './session';

const http = axios.create({ baseURL: API_BASE_URL, timeout: 15_000 });

let refreshing: Promise<Session> | null = null;
let onSessionExpired: () => void = () => undefined;

export function setSessionExpiredHandler(handler: () => void): void {
  onSessionExpired = handler;
}

/** A call that needs no sign-in. */
export async function publicRequest<T>(config: AxiosRequestConfig): Promise<T> {
  try {
    const response = await http.request<{ data: T }>(config);
    return response.data?.data;
  } catch (error) {
    throw toApiFailure(error);
  }
}

/** A signed-in call. Renews the access token when needed and retries once if it was refused. */
export async function request<T>(config: AxiosRequestConfig): Promise<T> {
  let session = await loadSession();
  if (!session) throw new ApiFailure('Please sign in again.', 401);
  if (Date.parse(session.accessTokenExpiresAt) - Date.now() < 30_000) {
    session = await renew(session);
  }
  try {
    return await publicRequest<T>(withToken(config, session));
  } catch (error) {
    if (!(error instanceof ApiFailure) || error.status !== 401) throw error;
    return publicRequest<T>(withToken(config, await renew(session)));
  }
}

function withToken(config: AxiosRequestConfig, session: Session): AxiosRequestConfig {
  return { ...config, headers: { ...config.headers, Authorization: `Bearer ${session.accessToken}` } };
}

/** Shared by parallel calls, because each refresh token works only once. */
function renew(session: Session): Promise<Session> {
  refreshing ??= (async () => {
    try {
      const tokens = await publicRequest<Omit<Session, 'user'>>({
        method: 'POST',
        url: '/auth/refresh',
        data: { refreshToken: session.refreshToken },
      });
      const renewed = { ...session, ...tokens };
      await saveSession(renewed);
      return renewed;
    } catch (error) {
      if (error instanceof ApiFailure && error.status === 401) {
        await clearSession();
        onSessionExpired();
      }
      throw error;
    } finally {
      refreshing = null;
    }
  })();
  return refreshing;
}
