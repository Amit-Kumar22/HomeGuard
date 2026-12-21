import { useMemo, useSyncExternalStore } from 'react';
import { useQuery } from '@tanstack/react-query';

import { readSetting, writeSetting } from '../../db/database';
import { request } from '../../services/api';
import { isOpen, statusAt } from './lifecycle';
import { activitiesVersion, allActivities, findActivity, subscribeToActivities } from './store';
import type { ActivityTemplate } from './types';

export function useOpenActivities(now: number) {
  const version = useSyncExternalStore(subscribeToActivities, activitiesVersion);
  // eslint-disable-next-line react-hooks/exhaustive-deps -- version marks a change in the database
  const all = useMemo(allActivities, [version]);
  return all
    .filter((a) => isOpen(statusAt(a, now)))
    .sort((a, b) => Date.parse(a.firstReminderAt) - Date.parse(b.firstReminderAt));
}

export function useActivity(clientId: string) {
  const version = useSyncExternalStore(subscribeToActivities, activitiesVersion);
  // eslint-disable-next-line react-hooks/exhaustive-deps -- version marks a change in the database
  return useMemo(() => findActivity(clientId), [clientId, version]);
}

/** Kept on the phone, so a timer can be started without network. */
export function useTemplates(householdId: number) {
  return useQuery({
    queryKey: ['templates', householdId],
    queryFn: async () => {
      const templates = await request<ActivityTemplate[]>({ url: '/activity-templates', params: { householdId } });
      writeSetting('templates', templates);
      return templates;
    },
    initialData: () => readSetting<ActivityTemplate[]>('templates') ?? undefined,
    initialDataUpdatedAt: 0,
  });
}
