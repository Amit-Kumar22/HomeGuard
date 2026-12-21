import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';

import { Button, Card, ErrorNote, Field, Loading, Screen, Section, Txt } from '../../components/ui';
import { request } from '../../services/api';
import { useSession } from '../../state/session';
import { useHouseholds, type Household } from './api';

/** Shown until the person has chosen a household. */
export function HouseholdSetupScreen() {
  const queries = useQueryClient();
  const { selectHousehold, signOut } = useSession();
  const households = useHouseholds();
  const [name, setName] = useState('');
  const [code, setCode] = useState('');
  const enter = (household: Household) => {
    void queries.invalidateQueries({ queryKey: ['households'] });
    selectHousehold(household.id);
  };
  const create = useMutation({
    mutationFn: () => request<Household>({ method: 'POST', url: '/households', data: { name } }),
    onSuccess: enter,
  });
  const join = useMutation({
    mutationFn: () => request<Household>({ method: 'POST', url: '/households/join', data: { code } }),
    onSuccess: enter,
  });
  return (
    <Screen top>
      <Txt variant="title">Your household</Txt>
      {households.isPending && <Loading />}
      {households.isError && <ErrorNote message={households.error.message} onRetry={() => void households.refetch()} />}
      {households.data?.map((household) => (
        <Button key={household.id} title={`Open ${household.name}`} large icon="home-outline" onPress={() => enter(household)} />
      ))}
      <Section title="Create a household">
        <Card>
          <Field label="Household name" value={name} onChangeText={setName} placeholder="Our home" maxLength={80} />
          {create.isError && <ErrorNote message={create.error.message} />}
          <Button title="Create" busy={create.isPending} disabled={!name.trim()} onPress={() => create.mutate()} />
        </Card>
      </Section>
      <Section title="Join with a code">
        <Card>
          <Field label="Invitation code" value={code} onChangeText={setCode} autoCapitalize="characters" autoCorrect={false} />
          {join.isError && <ErrorNote message={join.error.message} />}
          <Button title="Join" kind="secondary" busy={join.isPending} disabled={!code.trim()} onPress={() => join.mutate()} />
        </Card>
      </Section>
      <Button title="Sign out" kind="plain" onPress={() => void signOut()} />
    </Screen>
  );
}
