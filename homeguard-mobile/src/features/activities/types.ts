export type ActivityStatus = 'ACTIVE' | 'SNOOZED' | 'COMPLETED' | 'CANCELLED' | 'EXPIRED';
export type Priority = 'NORMAL' | 'HIGH';

export interface Person {
  id: number;
  name: string;
}

export interface ServerActivity {
  id: number;
  clientId: string;
  householdId: number;
  templateId: number | null;
  title: string;
  priority: Priority;
  status: ActivityStatus;
  startedBy: Person;
  startedAt: string;
  intervalMin: number;
  firstReminderAt: string;
  reminderOffsetsMin: number[];
  snoozedUntil: string | null;
  expiresAt: string;
  endedAt: string | null;
  endedBy: Person | null;
  scheduleVersion: number;
}

/** An activity as this phone knows it. The server id is missing until the start has synced. */
export interface LocalActivity extends Omit<ServerActivity, 'id'> {
  serverId: number | null;
  /** True on the phone that started it, which is the only one that rings for it. */
  ringsHere: boolean;
}

export interface ActivityTemplate {
  id: number;
  code: string;
  title: string;
  defaultIntervalMin: number;
  priority: Priority;
}
