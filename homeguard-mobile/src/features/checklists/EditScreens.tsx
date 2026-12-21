import { useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import { useState } from 'react';

import { Button, Card, ErrorNote, Field, Fill, Loading, Row, Screen, Section, Txt } from '../../components/ui';
import type { RootParams } from '../../navigation/types';
import { useSession } from '../../state/session';
import { useChecklistChange, useChecklists } from './api';

export function ChecklistItemsScreen() {
  const { checklistId } = useRoute<RouteProp<RootParams, 'ChecklistItems'>>().params;
  const householdId = useSession((s) => s.householdId)!;
  const checklists = useChecklists(householdId);
  const change = useChecklistChange();
  const [text, setText] = useState('');
  const checklist = checklists.data?.find((c) => c.id === checklistId);
  if (!checklist) {
    return (
      <Screen>
        {checklists.isError ? <ErrorNote message={checklists.error.message} onRetry={() => void checklists.refetch()} /> : <Loading />}
      </Screen>
    );
  }
  const add = () =>
    change.mutate(
      { method: 'POST', url: `/checklists/${checklistId}/items`, data: { householdId, text } },
      { onSuccess: () => setText('') },
    );
  return (
    <Screen>
      <Card>
        <Field label="Add an item for your household" value={text} onChangeText={setText} maxLength={200} />
        <Button title="Add" busy={change.isPending} disabled={!text.trim()} onPress={add} />
      </Card>
      {change.isError && <ErrorNote message={change.error.message} />}
      <Section title={checklist.title}>
        {checklist.items.map((item) => (
          <Card key={item.id}>
            <Row>
              <Fill><Txt>{item.text}</Txt></Fill>
              {item.custom && (
                <Button title="Remove" kind="danger"
                  onPress={() => change.mutate({ method: 'DELETE', url: `/checklist-items/${item.id}` })} />
              )}
            </Row>
          </Card>
        ))}
        <Txt variant="small" color="muted">Changes apply the next time you start this checklist.</Txt>
      </Section>
    </Screen>
  );
}

export function NewChecklistScreen() {
  const navigation = useNavigation();
  const householdId = useSession((s) => s.householdId)!;
  const change = useChecklistChange();
  const [title, setTitle] = useState('');
  const [lines, setLines] = useState('');
  const items = lines.split('\n').map((line) => line.trim()).filter(Boolean);
  const tooLong = items.some((item) => item.length > 200) || items.length > 40;
  const create = () =>
    change.mutate(
      { method: 'POST', url: '/checklists', data: { householdId, title, items } },
      { onSuccess: () => navigation.goBack() },
    );
  return (
    <Screen>
      <Card>
        <Field label="Name" value={title} onChangeText={setTitle} maxLength={80} placeholder="For example, before a party" />
        <Field label="Items, one per line" value={lines} onChangeText={setLines} multiline
          error={tooLong ? 'Use up to 40 items of 200 characters each' : undefined} />
        {change.isError && <ErrorNote message={change.error.message} />}
        <Button title="Create checklist" busy={change.isPending} disabled={!title.trim() || !items.length || tooLong} onPress={create} />
      </Card>
    </Screen>
  );
}
