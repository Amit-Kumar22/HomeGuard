import { useNavigation } from '@react-navigation/native';

import { dayAndTime } from '../../components/format';
import { Button, Card, Empty, ErrorNote, Fill, Icon, Loading, Row, SafetyNote, Screen, Section, Txt, type IconName } from '../../components/ui';
import { useSession } from '../../state/session';
import { useChecklistHistory, useChecklists, useStartSession, type Checklist, type ChecklistType } from './api';

export const CHECKLIST_ICON: Record<ChecklistType, IconName> = {
  NIGHT: 'moon-outline',
  LEAVING: 'exit-outline',
  VACATION: 'airplane-outline',
  CUSTOM: 'list-outline',
};

export function ChecklistCard({ checklist, householdId }: { checklist: Checklist; householdId: number }) {
  const navigation = useNavigation();
  const start = useStartSession(householdId);
  const open = () => {
    if (checklist.openSessionId) navigation.navigate('ChecklistSession', { sessionId: checklist.openSessionId });
    else start.mutate(checklist.id, { onSuccess: (s) => navigation.navigate('ChecklistSession', { sessionId: s.id }) });
  };
  return (
    <Card>
      <Row>
        <Icon name={CHECKLIST_ICON[checklist.type]} />
        <Fill>
          <Txt variant="label">{checklist.title}</Txt>
          <Txt variant="small" color="muted">
            {checklist.openSessionId ? 'Not finished yet' : `${checklist.items.length} items`}
          </Txt>
        </Fill>
      </Row>
      {start.isError && <ErrorNote message={start.error.message} />}
      <Row>
        <Button title={checklist.openSessionId ? 'Continue' : 'Start'} busy={start.isPending} onPress={open} />
        <Button title="Edit items" kind="secondary"
          onPress={() => navigation.navigate('ChecklistItems', { checklistId: checklist.id })} />
      </Row>
    </Card>
  );
}

export function ChecklistsScreen() {
  const navigation = useNavigation();
  const householdId = useSession((s) => s.householdId)!;
  const checklists = useChecklists(householdId);
  const history = useChecklistHistory(householdId);
  const refresh = () => void Promise.all([checklists.refetch(), history.refetch()]);
  return (
    <Screen refreshing={checklists.isRefetching} onRefresh={refresh}>
      {checklists.isPending && <Loading />}
      {checklists.isError && <ErrorNote message={checklists.error.message} onRetry={refresh} />}
      {checklists.data
        ?.filter((c) => c.type !== 'VACATION')
        .map((c) => <ChecklistCard key={c.id} checklist={c} householdId={householdId} />)}
      <Card onPress={() => navigation.navigate('Vacation')} label="Vacation mode">
        <Row>
          <Icon name="airplane-outline" />
          <Fill>
            <Txt variant="label">Vacation mode</Txt>
            <Txt variant="small" color="muted">Prepare the house for several days away</Txt>
          </Fill>
          <Icon name="chevron-forward" color="muted" />
        </Row>
      </Card>
      <Button title="Create your own checklist" kind="secondary" icon="add" onPress={() => navigation.navigate('NewChecklist')} />
      <SafetyNote />
      <Section title="Past checklists">
        {history.isError && <ErrorNote message={history.error.message} onRetry={() => void history.refetch()} />}
        {history.data?.items.length === 0 && <Empty icon="checkbox-outline" title="No checklists yet" />}
        {history.data?.items.map((s) => (
          <Card key={s.id} label={`${s.title}, open`} onPress={() => navigation.navigate('ChecklistSession', { sessionId: s.id })}>
            <Txt variant="label">{s.title}</Txt>
            <Txt variant="small" color="muted">
              {`${dayAndTime(s.startedAt)} · ${s.startedBy} · ${s.completionPercent}% ticked${s.status === 'IN_PROGRESS' ? ' · not finished' : ''}`}
            </Txt>
          </Card>
        ))}
      </Section>
    </Screen>
  );
}
