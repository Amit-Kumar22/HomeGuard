import { useInfiniteQuery, useQuery } from '@tanstack/react-query';
import { View } from 'react-native';

import { dayAndTime } from '../../components/format';
import { Button, Card, Empty, ErrorNote, Loading, Screen, Txt } from '../../components/ui';
import { request } from '../../services/api';
import { useSession } from '../../state/session';
import { ActivityStatusText } from '../activities/ActivityStatusText';
import type { ServerActivity } from '../activities/types';

export interface Page<T> {
  items: T[];
  page: number;
  hasNext: boolean;
}

function fetchHistory(householdId: number, page: number, size: number) {
  return request<Page<ServerActivity>>({ url: '/activities/history', params: { householdId, page, size } });
}

export function useRecentHistory(householdId: number) {
  return useQuery({ queryKey: ['history', householdId, 'recent'], queryFn: () => fetchHistory(householdId, 0, 3) });
}

export function HistoryRow({ activity }: { activity: ServerActivity }) {
  return (
    <View style={{ paddingVertical: 4 }}>
      <Txt variant="label">{activity.title}</Txt>
      <ActivityStatusText status={activity.status} />
      <Txt variant="small" color="muted">
        {`${dayAndTime(activity.startedAt)} · started by ${activity.startedBy.name}` +
          (activity.endedBy ? ` · ended by ${activity.endedBy.name}` : '')}
      </Txt>
    </View>
  );
}

export function HistoryScreen() {
  const householdId = useSession((s) => s.householdId)!;
  const history = useInfiniteQuery({
    queryKey: ['history', householdId, 'all'],
    queryFn: ({ pageParam }) => fetchHistory(householdId, pageParam, 20),
    initialPageParam: 0,
    getNextPageParam: (last) => (last.hasNext ? last.page + 1 : undefined),
  });
  const items = history.data?.pages.flatMap((page) => page.items) ?? [];
  return (
    <Screen refreshing={history.isRefetching && !history.isFetchingNextPage} onRefresh={() => void history.refetch()}>
      {history.isPending && <Loading />}
      {history.isError && <ErrorNote message={history.error.message} onRetry={() => void history.refetch()} />}
      {history.isSuccess && items.length === 0 && (
        <Empty icon="time-outline" title="Nothing here yet" detail="Finished reminders from your household appear here." />
      )}
      {items.map((activity) => <Card key={activity.id}><HistoryRow activity={activity} /></Card>)}
      {history.hasNextPage && (
        <Button title="Show more" kind="secondary" busy={history.isFetchingNextPage} onPress={() => void history.fetchNextPage()} />
      )}
    </Screen>
  );
}
