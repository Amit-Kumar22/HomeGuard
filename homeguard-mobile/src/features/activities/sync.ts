import { syncAlarms } from '../../notifications/alarms';
import { request } from '../../services/api';
import { ApiFailure } from '../../services/errors';
import { isOpen, mergeServer } from './lifecycle';
import {
  allActivities,
  deleteActivity,
  findActivity,
  hasPendingOperation,
  nextOperation,
  removeOperation,
  saveActivity,
  type QueuedOperation,
} from './store';
import type { ServerActivity } from './types';

let running: Promise<void> | null = null;
let again = false;

/**
 * Sends queued actions, then takes over the server's state, then corrects the alarms.
 * Alarms are corrected even when the network fails.
 */
export function syncActivities(householdId: number): Promise<void> {
  if (running) {
    // Something may have been queued after the current run passed that point.
    again = true;
    return running;
  }
  running = (async () => {
    try {
      do {
        again = false;
        await sendQueued();
        await pull(householdId);
      } while (again);
    } finally {
      running = null;
      await syncAlarms();
    }
  })();
  return running;
}

async function sendQueued(): Promise<void> {
  for (let item = nextOperation(); item; item = nextOperation()) {
    try {
      const saved = await send(item);
      removeOperation(item.id);
      if (saved) accept(saved);
    } catch (error) {
      if (!(error instanceof ApiFailure) || error.isTemporary) throw error;
      // The server refused for good, for example someone else finished it first.
      removeOperation(item.id);
      await refreshOne(item.clientId);
    }
  }
}

async function send({ clientId, operation }: QueuedOperation): Promise<ServerActivity | null> {
  if (operation.type === 'start') {
    return request<ServerActivity>({ method: 'POST', url: '/activities/start', data: operation.request });
  }
  const serverId = findActivity(clientId)?.serverId;
  if (!serverId) return null;
  return request<ServerActivity>({
    method: 'POST',
    url: `/activities/${serverId}/${operation.type}`,
    data: {
      occurredAt: operation.at,
      ...(operation.type === 'snooze' ? { minutes: operation.minutes } : {}),
    },
  });
}

async function pull(householdId: number): Promise<void> {
  const active = await request<ServerActivity[]>({ url: '/activities/active', params: { householdId } });
  active.forEach(accept);
  const stillOpen = new Set(active.map((a) => a.clientId));
  const closedElsewhere = allActivities().filter(
    (a) => a.serverId && isOpen(a.status) && !stillOpen.has(a.clientId) && !hasPendingOperation(a.clientId),
  );
  for (const activity of closedElsewhere) await refreshOne(activity.clientId);
  const dayAgo = Date.now() - 24 * 60 * 60_000;
  allActivities()
    .filter((a) => a.endedAt && Date.parse(a.endedAt) < dayAgo && !hasPendingOperation(a.clientId))
    .forEach((a) => deleteActivity(a.clientId));
}

async function refreshOne(clientId: string): Promise<void> {
  const local = findActivity(clientId);
  if (!local) return;
  if (!local.serverId) {
    // The server refused to create it. The timer keeps ringing on this phone only.
    return;
  }
  try {
    accept(await request<ServerActivity>({ url: `/activities/${local.serverId}` }));
  } catch (error) {
    if (error instanceof ApiFailure && error.status === 404) deleteActivity(clientId);
    else throw error;
  }
}

function accept(server: ServerActivity): void {
  const local = findActivity(server.clientId);
  if (local && hasPendingOperation(server.clientId)) {
    // Newer local actions are still waiting. Remember only the id they need.
    if (!local.serverId) saveActivity({ ...local, serverId: server.id });
    return;
  }
  saveActivity(mergeServer(local, server));
}
