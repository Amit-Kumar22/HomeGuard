import { useNavigation } from '@react-navigation/native';
import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';
import { View } from 'react-native';

import { useNow } from '../../components/format';
import { Button, Card, Empty, ErrorNote, Fill, Icon, Loading, Row, SafetyNote, Screen, Section, Txt } from '../../components/ui';
import { useHealth } from '../../notifications/health';
import { useSession } from '../../state/session';
import { space } from '../../theme/theme';
import { ActivityCard } from '../activities/ActivityCard';
import { useOpenActivities, useTemplates } from '../activities/hooks';
import { syncActivities } from '../activities/sync';
import { useChecklists, useStartSession, useVacation, type Checklist } from '../checklists/api';
import { CHECKLIST_ICON } from '../checklists/ChecklistsScreen';
import { HistoryRow, useRecentHistory } from '../history/HistoryScreen';
import { useHousehold, useMembers } from '../household/api';

function greeting(hour: number): string {
  if (hour >= 4 && hour < 12) return 'Good morning';
  return hour >= 12 && hour < 17 ? 'Good afternoon' : 'Good evening';
}

function ChecklistTile({ checklist, householdId }: { checklist: Checklist; householdId: number }) {
  const navigation = useNavigation();
  const start = useStartSession(householdId);
  const open = () => {
    if (checklist.openSessionId) navigation.navigate('ChecklistSession', { sessionId: checklist.openSessionId });
    else if (!start.isPending) {
      start.mutate(checklist.id, { onSuccess: (s) => navigation.navigate('ChecklistSession', { sessionId: s.id }) });
    }
  };
  return (
    <Card label={checklist.title} style={{ flexGrow: 1, flexBasis: '45%' }} onPress={open}>
      <Icon name={CHECKLIST_ICON[checklist.type]} />
      <Txt variant="label">{checklist.title}</Txt>
      <Txt variant="small" color={start.isError ? 'danger' : 'muted'}>
        {start.isError ? 'Could not start. Try again.' : checklist.openSessionId ? 'Continue' : 'Start'}
      </Txt>
    </Card>
  );
}

export function HomeScreen() {
  const navigation = useNavigation();
  const { user, householdId } = useSession();
  const id = householdId!;
  const now = useNow();
  const household = useHousehold(id);
  const members = useMembers(id);
  const open = useOpenActivities(now);
  const templates = useTemplates(id);
  const recent = useRecentHistory(id);
  const checklists = useChecklists(id);
  const vacation = useVacation(id);
  const health = useHealth();
  const [pulling, setPulling] = useState(false);
  const sync = useMutation({ networkMode: 'always', mutationFn: () => syncActivities(id) });
  const refresh = async () => {
    setPulling(true);
    await Promise.allSettled([sync.mutateAsync(), recent.refetch(), members.refetch(), checklists.refetch(), vacation.refetch()]);
    setPulling(false);
  };
  const mine = open.filter((a) => a.startedBy.id === user?.id);
  const family = open.filter((a) => a.startedBy.id !== user?.id);
  const problems = health.data?.filter((item) => !item.ok) ?? [];
  const warning = problems.some((item) => item.stopsReminders)
    ? 'Reminders may not ring on this phone. Tap to fix.'
    : 'Family alerts may arrive late on this phone. Tap to fix.';
  return (
    <Screen top refreshing={pulling} onRefresh={() => void refresh()}>
      <Row>
        <Fill>
          <Txt variant="title">{`${greeting(new Date(now).getHours())}, ${user?.name ?? ''}`}</Txt>
          <Txt color="muted">
            {[household?.name, members.data && `${members.data.length} member${members.data.length === 1 ? '' : 's'}`]
              .filter(Boolean)
              .join(' · ')}
          </Txt>
        </Fill>
      </Row>
      {problems.length > 0 && (
        <Card tone="warningSoft" label={warning} onPress={() => navigation.navigate('HealthCheck')}>
          <Row>
            <Icon name="alert-circle" color="warning" />
            <Fill><Txt variant="label" color="warning">{warning}</Txt></Fill>
          </Row>
        </Card>
      )}
      {sync.isError && <ErrorNote message="Could not update. Your own reminders still work." />}

      <Section title="Active reminders">
        {mine.length === 0 ? (
          <Empty icon="checkmark-done-outline" title="No active reminders" detail="Start one when you begin cooking or switch something on." />
        ) : (
          mine.map((a) => <ActivityCard key={a.clientId} activity={a} now={now} />)
        )}
      </Section>

      <Section title="Quick start">
        {templates.isError && !templates.data && (
          <ErrorNote message={templates.error.message} onRetry={() => void templates.refetch()} />
        )}
        {templates.isPending && <Loading />}
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: space.md }}>
          {templates.data?.map((template) => (
            <Card key={template.id} label={`Start ${template.title}`} style={{ flexGrow: 1, flexBasis: '45%' }}
              onPress={() => navigation.navigate('StartActivity', { templateId: template.id })}>
              <Txt variant="label">{template.title}</Txt>
              <Txt variant="small" color="muted">
                {template.code === 'CUSTOM' ? 'Choose your own' : `Remind in ${template.defaultIntervalMin} min`}
              </Txt>
            </Card>
          ))}
        </View>
        <SafetyNote compact />
      </Section>

      <Section title="Safety checks">
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: space.md }}>
          {checklists.data
            ?.filter((c) => c.type === 'NIGHT' || c.type === 'LEAVING')
            .map((c) => <ChecklistTile key={c.id} checklist={c} householdId={id} />)}
          <Card label="Vacation mode" style={{ flexGrow: 1, flexBasis: '45%' }} onPress={() => navigation.navigate('Vacation')}>
            <Icon name="airplane-outline" />
            <Txt variant="label">Vacation mode</Txt>
            <Txt variant="small" color="muted">
              {vacation.data ? (vacation.data.status === 'PREPARING' ? 'Getting ready' : 'On') : 'Off'}
            </Txt>
          </Card>
        </View>
        {checklists.isError && <ErrorNote message={checklists.error.message} onRetry={() => void checklists.refetch()} />}
      </Section>

      <Section title="Family activity">
        {family.length === 0 ? (
          <Txt color="muted">No one else has an active reminder.</Txt>
        ) : (
          family.map((a) => <ActivityCard key={a.clientId} activity={a} now={now} />)
        )}
      </Section>

      <Section title="Recent"
        action={<Button title="See all" kind="plain" onPress={() => navigation.navigate('Tabs', { screen: 'History' })} />}>
        {recent.data?.items.length ? (
          <Card>{recent.data.items.map((a) => <HistoryRow key={a.id} activity={a} />)}</Card>
        ) : (
          <Txt color="muted">{recent.isError ? 'Could not load recent activity.' : 'Finished reminders appear here.'}</Txt>
        )}
      </Section>
    </Screen>
  );
}
