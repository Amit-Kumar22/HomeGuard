import { Txt } from '../../components/ui';
import type { ActivityStatus } from './types';

/** Describes only what a person did, never the state of an appliance. */
const TEXT = {
  ACTIVE: ['Waiting for confirmation', 'primary'],
  SNOOZED: ['Snoozed', 'warning'],
  COMPLETED: ['Marked done', 'primary'],
  CANCELLED: ['Cancelled', 'muted'],
  EXPIRED: ['Nobody confirmed', 'danger'],
} as const satisfies Record<ActivityStatus, readonly [string, string]>;

export function ActivityStatusText({ status }: { status: ActivityStatus }) {
  const [text, color] = TEXT[status];
  return <Txt variant="label" color={color}>{text}</Txt>;
}
