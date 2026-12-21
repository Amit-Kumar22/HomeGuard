import { useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';

import { Button, Chips, ErrorNote, Field, Loading, SafetyNote, Screen, Section } from '../../components/ui';
import type { RootParams } from '../../navigation/types';
import { askForNotifications } from '../../notifications/permission';
import { useSession } from '../../state/session';
import { startActivity } from './actions';
import { useTemplates } from './hooks';
import type { ActivityTemplate, Priority } from './types';

const INTERVALS = [5, 10, 15, 30, 45];

export function StartActivityScreen() {
  const householdId = useSession((s) => s.householdId)!;
  const initial = useRoute<RouteProp<RootParams, 'StartActivity'>>().params?.templateId;
  const templates = useTemplates(householdId);
  if (!templates.data) {
    return (
      <Screen>
        {templates.isError ? (
          <ErrorNote message={templates.error.message} onRetry={() => void templates.refetch()} />
        ) : (
          <Loading />
        )}
      </Screen>
    );
  }
  return <StartForm householdId={householdId} templates={templates.data} initial={initial} />;
}

function StartForm({ householdId, templates, initial }: { householdId: number; templates: ActivityTemplate[]; initial?: number }) {
  const navigation = useNavigation();
  const [template, setTemplate] = useState(templates.find((t) => t.id === initial) ?? templates[0]);
  const [title, setTitle] = useState('');
  const [minutes, setMinutes] = useState(String(template?.defaultIntervalMin ?? 10));
  const [priority, setPriority] = useState<Priority>(template?.priority ?? 'NORMAL');
  const isCustom = template?.code === 'CUSTOM';
  const intervalMin = Number(minutes);
  const validMinutes = Number.isInteger(intervalMin) && intervalMin >= 1 && intervalMin <= 1440;
  const finalTitle = title.trim() || (isCustom ? '' : (template?.title ?? ''));
  const start = useMutation({
    // Works without network, so it must not wait for a connection.
    networkMode: 'always',
    mutationFn: async () => {
      await askForNotifications();
      return startActivity({ householdId, templateId: template?.id ?? null, title: finalTitle, intervalMin, priority });
    },
    onSuccess: () => navigation.goBack(),
  });
  const choose = (id: number) => {
    const next = templates.find((t) => t.id === id);
    if (!next) return;
    setTemplate(next);
    setMinutes(String(next.defaultIntervalMin));
    setPriority(next.priority);
  };
  return (
    <Screen>
      <Section title="What should we remind you about?">
        <Chips options={templates.map((t) => ({ value: t.id, label: t.title }))} value={template?.id ?? null} onChange={choose} />
        <Field label={isCustom ? 'Name' : 'Name (optional)'} value={title} onChangeText={setTitle} maxLength={80}
          placeholder={isCustom ? 'For example, soak dal' : template?.title} />
      </Section>
      <Section title="First reminder after">
        <Chips options={INTERVALS.map((value) => ({ value, label: `${value} min` }))}
          value={validMinutes ? intervalMin : null} onChange={(value) => setMinutes(String(value))} />
        <Field label="Minutes" value={minutes} onChangeText={setMinutes} keyboardType="number-pad" maxLength={4}
          hint="A reminder time, not a safe running time"
          error={validMinutes ? undefined : 'Enter 1 to 1440 minutes'} />
      </Section>
      <Section title="Priority">
        <Chips<Priority>
          options={[{ value: 'HIGH', label: 'High' }, { value: 'NORMAL', label: 'Normal' }]}
          value={priority} onChange={setPriority} />
      </Section>
      {start.isError && <ErrorNote message="The reminder could not be set. Please try again." />}
      <Button title="Start reminder" large icon="play" busy={start.isPending}
        disabled={!validMinutes || !finalTitle} onPress={() => start.mutate()} />
      <SafetyNote />
    </Screen>
  );
}
