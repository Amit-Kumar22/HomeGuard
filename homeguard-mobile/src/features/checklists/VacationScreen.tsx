import { DateTimePickerAndroid } from '@react-native-community/datetimepicker';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { Alert } from 'react-native';

import { Button, Card, ErrorNote, Fill, Loading, Row, SafetyNote, Screen, Section, Txt } from '../../components/ui';
import { request } from '../../services/api';
import { useSession } from '../../state/session';
import { useChecklistSession, useVacation, type Vacation } from './api';
import { Progress, SessionItems } from './SessionScreen';

/** Calendar dates have no timezone, so they are built from local parts and never from UTC. */
function toDateText(date: Date): string {
  const two = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${two(date.getMonth() + 1)}-${two(date.getDate())}`;
}

function showDate(text: string): string {
  const [year = 0, month = 1, day = 1] = text.split('-').map(Number);
  return new Date(year, month - 1, day).toLocaleDateString([], { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric' });
}

function inDays(days: number): Date {
  const date = new Date();
  date.setDate(date.getDate() + days);
  return date;
}

function DateRow({ label, value, minimum, onChange }: { label: string; value: Date; minimum: Date; onChange: (d: Date) => void }) {
  const pick = () =>
    DateTimePickerAndroid.open({
      value,
      minimumDate: minimum,
      mode: 'date',
      onChange: (event, date) => {
        if (event.type === 'set' && date) onChange(date);
      },
    });
  return (
    <Row>
      <Fill>
        <Txt variant="label">{label}</Txt>
        <Txt>{showDate(toDateText(value))}</Txt>
      </Fill>
      <Button title="Change" kind="secondary" onPress={pick} />
    </Row>
  );
}

export function VacationScreen() {
  const householdId = useSession((s) => s.householdId)!;
  const vacation = useVacation(householdId);
  if (vacation.isPending) return <Screen><Loading /></Screen>;
  if (vacation.isError) {
    return <Screen><ErrorNote message={vacation.error.message} onRetry={() => void vacation.refetch()} /></Screen>;
  }
  return vacation.data ? <CurrentVacation vacation={vacation.data} /> : <PlanVacation householdId={householdId} />;
}

function PlanVacation({ householdId }: { householdId: number }) {
  const queries = useQueryClient();
  const [departure, setDeparture] = useState(() => inDays(1));
  const [returning, setReturning] = useState(() => inDays(4));
  const start = useMutation({
    mutationFn: () =>
      request<Vacation>({
        method: 'POST',
        url: '/vacations',
        data: { householdId, departureDate: toDateText(departure), returnDate: toDateText(returning) },
      }),
    onSuccess: () => queries.invalidateQueries({ queryKey: ['vacation'] }),
  });
  return (
    <Screen>
      <Card>
        <DateRow label="Leaving on" value={departure} minimum={new Date()}
          onChange={(date) => {
            setDeparture(date);
            if (returning < date) setReturning(date);
          }} />
        <DateRow label="Back on" value={returning} minimum={departure} onChange={setReturning} />
      </Card>
      {start.isError && <ErrorNote message={start.error.message} />}
      <Button title="Turn on vacation mode" large busy={start.isPending} onPress={() => start.mutate()} />
      <Txt variant="small" color="muted">This opens a checklist. HomeGuard does not switch anything off for you.</Txt>
    </Screen>
  );
}

function CurrentVacation({ vacation }: { vacation: Vacation }) {
  const queries = useQueryClient();
  const live = useChecklistSession(vacation.session.id);
  const session = live.data ?? vacation.session;
  const missed = session.responses.filter((r) => !r.checked);
  const preparing = vacation.status === 'PREPARING';
  const change = useMutation({
    mutationFn: (action: 'confirm' | 'end') =>
      request<Vacation>({ method: 'POST', url: `/vacations/${vacation.id}/${action}` }),
    onSuccess: () => {
      for (const key of ['vacation', 'checklist-session', 'checklist-history', 'checklists']) {
        void queries.invalidateQueries({ queryKey: [key] });
      }
    },
  });
  const confirm = () =>
    Alert.alert(
      'Ready to leave?',
      missed.length
        ? `Still not ticked:\n${missed.map((r) => `• ${r.text}`).join('\n')}`
        : 'You ticked every item. Take one last look around before you go.',
      [
        { text: 'Go back', style: 'cancel' },
        { text: missed.length ? 'Confirm anyway' : 'Confirm', onPress: () => change.mutate('confirm') },
      ],
    );
  const end = () =>
    Alert.alert('Turn off vacation mode?', undefined, [
      { text: 'Keep on', style: 'cancel' },
      { text: 'Turn off', onPress: () => change.mutate('end') },
    ]);
  return (
    <Screen refreshing={live.isRefetching} onRefresh={() => void live.refetch()}>
      <Card tone={preparing ? 'card' : 'primarySoft'}>
        <Txt variant="heading">{preparing ? 'Getting ready' : 'Preparation confirmed'}</Txt>
        <Txt>{`${showDate(vacation.departureDate)} to ${showDate(vacation.returnDate)}`}</Txt>
        <Progress session={session} />
      </Card>
      <Section title="Checklist"><SessionItems session={session} /></Section>
      {change.isError && <ErrorNote message={change.error.message} />}
      {preparing && <Button title="Final confirmation" large busy={change.isPending} onPress={confirm} />}
      <Button title="Turn off vacation mode" kind="secondary" disabled={change.isPending} onPress={end} />
      <SafetyNote compact />
    </Screen>
  );
}
