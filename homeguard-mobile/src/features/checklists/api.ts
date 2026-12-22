import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { noteChecklistFinished, syncChecklistAlarms } from '../../notifications/checklistAlarms';
import { request } from '../../services/api';
import { queryClient } from '../../state/queryClient';
import type { Page } from '../history/HistoryScreen';

export type ChecklistType = 'NIGHT' | 'LEAVING' | 'VACATION' | 'CUSTOM';

export interface Checklist {
  id: number;
  type: ChecklistType;
  title: string;
  custom: boolean;
  items: { id: number; text: string; custom: boolean }[];
  openSessionId: number | null;
}

export interface ChecklistSession {
  id: number;
  checklistId: number;
  type: ChecklistType;
  title: string;
  status: 'IN_PROGRESS' | 'COMPLETED';
  startedBy: string;
  startedAt: string;
  completedAt: string | null;
  completionPercent: number;
  responses: { id: number; text: string; checked: boolean; checkedBy: string | null; checkedAt: string | null }[];
}

export interface Vacation {
  id: number;
  departureDate: string;
  returnDate: string;
  status: 'PREPARING' | 'CONFIRMED' | 'ENDED';
  confirmedAt: string | null;
  session: ChecklistSession;
}

export function useChecklists(householdId: number) {
  return useQuery({
    queryKey: ['checklists', householdId],
    queryFn: () => request<Checklist[]>({ url: '/checklists', params: { householdId } }),
  });
}

export function useChecklistHistory(householdId: number) {
  return useQuery({
    queryKey: ['checklist-history', householdId],
    queryFn: () =>
      request<Page<ChecklistSession>>({ url: '/checklist-sessions', params: { householdId, size: 30 } }),
  });
}

export function useChecklistSession(id: number) {
  return useQuery({
    queryKey: ['checklist-session', id],
    queryFn: () => request<ChecklistSession>({ url: `/checklist-sessions/${id}` }),
    // Another family member may be ticking items in the same session.
    refetchInterval: (query) => (query.state.data?.status === 'IN_PROGRESS' ? 15_000 : false),
  });
}

export function useVacation(householdId: number) {
  return useQuery({
    queryKey: ['vacation', householdId],
    queryFn: () => request<Vacation | null>({ url: '/vacations/current', params: { householdId } }),
  });
}

function useRefreshLists() {
  const queries = useQueryClient();
  return () => {
    for (const key of ['checklists', 'checklist-history', 'vacation']) {
      void queries.invalidateQueries({ queryKey: [key] });
    }
  };
}

export function useStartSession(householdId: number) {
  const refresh = useRefreshLists();
  return useMutation({
    mutationFn: (checklistId: number) =>
      request<ChecklistSession>({ method: 'POST', url: `/checklists/${checklistId}/sessions`, data: { householdId } }),
    onSuccess: refresh,
  });
}

/** Shows the tick at once and takes it back if the server did not save it. */
export function useMarkItem(sessionId: number) {
  const queries = useQueryClient();
  const key = ['checklist-session', sessionId];
  return useMutation({
    scope: { id: `session-${sessionId}` },
    mutationFn: ({ id, checked }: { id: number; checked: boolean }) =>
      request<ChecklistSession>({ method: 'PUT', url: `/checklist-responses/${id}`, data: { checked } }),
    onMutate: async ({ id, checked }) => {
      await queries.cancelQueries({ queryKey: key });
      queries.setQueryData<ChecklistSession>(
        key,
        (old) => old && { ...old, responses: old.responses.map((r) => (r.id === id ? { ...r, checked } : r)) },
      );
    },
    onSettled: () => {
      // While more ticks are waiting, an older answer would undo them on screen.
      if (queries.isMutating() <= 1) void queries.invalidateQueries({ queryKey: key });
    },
  });
}

export function useFinishSession(sessionId: number) {
  const queries = useQueryClient();
  const refresh = useRefreshLists();
  return useMutation({
    mutationFn: () =>
      request<ChecklistSession>({ method: 'POST', url: `/checklist-sessions/${sessionId}/complete` }),
    onSuccess: (session) => {
      queries.setQueryData(['checklist-session', sessionId], session);
      refresh();
      // Silences today's daily alarm for this checklist.
      noteChecklistFinished(session.checklistId, session.completedAt ? Date.parse(session.completedAt) : Date.now());
      void syncChecklistAlarms();
    },
  });
}

export function useChecklistChange() {
  const refresh = useRefreshLists();
  return useMutation({
    mutationFn: (config: { method: string; url: string; data?: object }) => request(config),
    onSuccess: refresh,
  });
}

/** For a tapped checklist alarm: continues the unfinished session, or starts one. Returns its id. */
export async function openChecklist(householdId: number, checklistId: number): Promise<number> {
  const checklists = await request<Checklist[]>({ url: '/checklists', params: { householdId } });
  const checklist = checklists.find((c) => c.id === checklistId);
  if (!checklist) throw new Error('This checklist no longer exists.');
  if (checklist.openSessionId) return checklist.openSessionId;
  const session = await request<ChecklistSession>({
    method: 'POST',
    url: `/checklists/${checklistId}/sessions`,
    data: { householdId },
  });
  for (const key of ['checklists', 'checklist-history']) void queryClient.invalidateQueries({ queryKey: [key] });
  return session.id;
}
