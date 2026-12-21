import { randomUUID } from 'expo-crypto';

import { readSetting, writeSetting } from '../db/database';

/** Identifies this installation, so the server knows which phone rings. */
export function installationId(): string {
  const existing = readSetting<string>('installationId');
  if (existing) return existing;
  const created = randomUUID();
  writeSetting('installationId', created);
  return created;
}
