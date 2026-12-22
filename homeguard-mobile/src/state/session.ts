import { create } from 'zustand';

import { readSetting, writeSetting } from '../db/database';
import { clearActivities } from '../features/activities/store';
import { cancelAllAlarms } from '../notifications/alarms';
import { forgetChecklistAlarms } from '../notifications/checklistAlarms';
import { publicRequest, request, setSessionExpiredHandler } from '../services/api';
import { installationId } from '../services/installation';
import { clearSession, loadSession, saveSession, type Session, type User } from '../services/session';
import { queryClient } from './queryClient';

interface SessionState {
  status: 'loading' | 'signedOut' | 'signedIn';
  user: User | null;
  householdId: number | null;
  restore: () => Promise<void>;
  signIn: (session: Session) => Promise<void>;
  signOut: () => Promise<void>;
  setUser: (user: User) => Promise<void>;
  selectHousehold: (id: number | null) => void;
}

export const useSession = create<SessionState>((set) => ({
  status: 'loading',
  user: null,
  householdId: null,

  restore: async () => {
    const session = await loadSession();
    set({
      status: session ? 'signedIn' : 'signedOut',
      user: session?.user ?? null,
      householdId: readSetting<number>('householdId'),
    });
  },

  signIn: async (session) => {
    // Timers survive an expired session, but never move to a different person.
    if (readSetting<number>('userId') !== session.user.id) {
      await forgetLocalData();
      set({ householdId: null });
    }
    writeSetting('userId', session.user.id);
    await saveSession(session);
    set({ status: 'signedIn', user: session.user });
  },

  signOut: async () => {
    const session = await loadSession();
    if (session) {
      // Best effort: signing out must also work without network.
      await request({ method: 'POST', url: '/devices/unregister', data: { installationId: installationId() } })
        .then(() =>
          request({ method: 'POST', url: '/auth/logout', data: { refreshToken: session.refreshToken } }),
        )
        .catch(() => undefined);
    }
    await clearSession();
    await forgetLocalData();
    set({ status: 'signedOut', user: null, householdId: null });
  },

  setUser: async (user) => {
    const session = await loadSession();
    if (session) await saveSession({ ...session, user });
    set({ user });
  },

  selectHousehold: (id) => {
    writeSetting('householdId', id);
    set({ householdId: id });
  },
}));

setSessionExpiredHandler(() => useSession.setState({ status: 'signedOut', user: null }));

async function forgetLocalData(): Promise<void> {
  clearActivities();
  writeSetting('householdId', null);
  writeSetting('templates', null);
  forgetChecklistAlarms();
  queryClient.clear();
  await cancelAllAlarms();
}

export function authRequest(path: string, data: object): Promise<Session> {
  return publicRequest<Session>({ method: 'POST', url: path, data });
}
