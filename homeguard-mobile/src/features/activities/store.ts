import { db } from '../../db/database';
import type { ActivityAction } from './lifecycle';
import type { LocalActivity } from './types';

export interface StartRequest {
  clientId: string;
  householdId: number;
  templateId: number | null;
  title: string;
  intervalMin: number;
  priority: LocalActivity['priority'];
  startedAt: string;
  installationId: string;
}

export type Operation = { type: 'start'; request: StartRequest } | ActivityAction;

export interface QueuedOperation {
  id: number;
  clientId: string;
  operation: Operation;
}

const listeners = new Set<() => void>();
let version = 0;

/** Lets screens re-read after any change made in this process. */
export function subscribeToActivities(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function activitiesVersion(): number {
  return version;
}

export function notifyActivitiesChanged(): void {
  version++;
  listeners.forEach((listener) => listener());
}

export function allActivities(): LocalActivity[] {
  return db()
    .getAllSync<{ data: string }>('SELECT data FROM activities')
    .map((row) => JSON.parse(row.data) as LocalActivity);
}

export function findActivity(clientId: string): LocalActivity | null {
  const row = db().getFirstSync<{ data: string }>(
    'SELECT data FROM activities WHERE client_id = ?',
    clientId,
  );
  return row ? (JSON.parse(row.data) as LocalActivity) : null;
}

export function saveActivity(activity: LocalActivity): void {
  db().runSync(
    'INSERT OR REPLACE INTO activities (client_id, data) VALUES (?, ?)',
    activity.clientId,
    JSON.stringify(activity),
  );
  notifyActivitiesChanged();
}

export function deleteActivity(clientId: string): void {
  db().withTransactionSync(() => {
    db().runSync('DELETE FROM outbox WHERE client_id = ?', clientId);
    db().runSync('DELETE FROM activities WHERE client_id = ?', clientId);
  });
  notifyActivitiesChanged();
}

/** Saves the new state and the operation to send together, so neither can be lost alone. */
export function saveWithOperation(activity: LocalActivity, operation: Operation): void {
  db().withTransactionSync(() => {
    saveActivity(activity);
    db().runSync(
      'INSERT INTO outbox (client_id, operation) VALUES (?, ?)',
      activity.clientId,
      JSON.stringify(operation),
    );
  });
}

export function nextOperation(): QueuedOperation | null {
  const row = db().getFirstSync<{ id: number; client_id: string; operation: string }>(
    'SELECT id, client_id, operation FROM outbox ORDER BY id LIMIT 1',
  );
  return row
    ? { id: row.id, clientId: row.client_id, operation: JSON.parse(row.operation) as Operation }
    : null;
}

export function removeOperation(id: number): void {
  db().runSync('DELETE FROM outbox WHERE id = ?', id);
}

export function hasPendingOperation(clientId: string): boolean {
  return db().getFirstSync('SELECT 1 FROM outbox WHERE client_id = ? LIMIT 1', clientId) !== null;
}

export function clearActivities(): void {
  db().execSync('DELETE FROM outbox; DELETE FROM activities;');
  notifyActivitiesChanged();
}
