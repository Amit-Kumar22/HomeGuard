import { useNavigation } from '@react-navigation/native';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import * as Application from 'expo-application';
import { getCalendars } from 'expo-localization';
import { useState } from 'react';
import { Alert } from 'react-native';

import { Button, Card, Chips, ErrorNote, Field, Fill, Icon, Loading, Row, SafetyNote, Screen, Section, Toggle, Txt, type IconName } from '../../components/ui';
import { request } from '../../services/api';
import type { User } from '../../services/session';
import { useSession } from '../../state/session';
import { useOpenActivities } from '../activities/hooks';

function LinkCard({ icon, title, detail, onPress }: { icon: IconName; title: string; detail: string; onPress: () => void }) {
  return (
    <Card onPress={onPress} label={title}>
      <Row>
        <Icon name={icon} />
        <Fill>
          <Txt variant="label">{title}</Txt>
          <Txt variant="small" color="muted">{detail}</Txt>
        </Fill>
        <Icon name="chevron-forward" color="muted" />
      </Row>
    </Card>
  );
}

export function SettingsScreen() {
  const navigation = useNavigation();
  const { user, signOut } = useSession();
  const ringing = useOpenActivities(Date.now()).filter((a) => a.ringsHere).length;
  const out = useMutation({ networkMode: 'always', mutationFn: signOut });
  const confirm = () =>
    Alert.alert(
      'Sign out?',
      ringing ? `${ringing} active reminder(s) will stop ringing on this phone.` : 'You can sign in again any time.',
      [
        { text: 'Stay', style: 'cancel' },
        { text: 'Sign out', style: 'destructive', onPress: () => out.mutate() },
      ],
    );
  return (
    <Screen>
      <LinkCard icon="person-outline" title={user?.name ?? 'Profile'} detail={user?.email ?? user?.mobile ?? ''}
        onPress={() => navigation.navigate('Profile')} />
      <LinkCard icon="pulse-outline" title="Reminder check" detail="Make sure reminders can ring on this phone"
        onPress={() => navigation.navigate('HealthCheck')} />
      <LinkCard icon="people-outline" title="Family alerts" detail="When others are told, and when you are"
        onPress={() => navigation.navigate('AlertPreferences')} />
      <SafetyNote />
      <Button title="Sign out" kind="danger" busy={out.isPending} onPress={confirm} />
      <Txt variant="small" color="muted" center>{`HomeGuard ${Application.nativeApplicationVersion ?? ''}`}</Txt>
    </Screen>
  );
}

export function ProfileScreen() {
  const { user, setUser } = useSession();
  const [name, setName] = useState(user?.name ?? '');
  const save = useMutation({
    mutationFn: async () =>
      setUser(
        await request<User>({
          method: 'PUT',
          url: '/users/me',
          data: { name, timezone: getCalendars()[0]?.timeZone ?? user?.timezone },
        }),
      ),
  });
  return (
    <Screen>
      <Card>
        <Field label="Your name" value={name} onChangeText={setName} maxLength={80} />
        {user?.email && <Txt variant="small" color="muted">{user.email}</Txt>}
        {user?.mobile && <Txt variant="small" color="muted">{user.mobile}</Txt>}
        {save.isError && <ErrorNote message={save.error.message} />}
        {save.isSuccess && <Txt variant="small" color="primary">Saved</Txt>}
        <Button title="Save" busy={save.isPending} disabled={!name.trim()} onPress={() => save.mutate()} />
      </Card>
    </Screen>
  );
}

interface Preferences {
  receiveEscalations: boolean;
  escalateMyActivities: boolean;
  delayMin: number;
}

export function AlertPreferencesScreen() {
  const householdId = useSession((s) => s.householdId)!;
  const queries = useQueryClient();
  const key = ['preferences', householdId];
  const preferences = useQuery({
    queryKey: key,
    queryFn: () => request<Preferences>({ url: '/notification-preferences', params: { householdId } }),
  });
  const save = useMutation({
    mutationFn: (data: Preferences) =>
      request<Preferences>({ method: 'PUT', url: '/notification-preferences', data: { householdId, ...data } }),
    onMutate: (data) => queries.setQueryData(key, data),
    onError: () => void queries.invalidateQueries({ queryKey: key }),
  });
  const { data } = preferences;
  return (
    <Screen>
      {preferences.isPending && <Loading />}
      {preferences.isError && <ErrorNote message={preferences.error.message} onRetry={() => void preferences.refetch()} />}
      {save.isError && <ErrorNote message={save.error.message} />}
      {data && (
        <>
          <Card>
            <Toggle title="Alert my family" detail="If I do not confirm one of my reminders"
              value={data.escalateMyActivities} onChange={(value) => save.mutate({ ...data, escalateMyActivities: value })} />
          </Card>
          {data.escalateMyActivities && (
            <Section title="How long after the first reminder?">
              <Chips options={[5, 10, 15, 30, 60].map((value) => ({ value, label: `${value} min` }))}
                value={data.delayMin} onChange={(delayMin) => save.mutate({ ...data, delayMin })} />
              <Txt variant="small" color="muted">Applies to reminders you start from now on.</Txt>
            </Section>
          )}
          <Card>
            <Toggle title="Alert me" detail="If someone else does not confirm theirs"
              value={data.receiveEscalations} onChange={(value) => save.mutate({ ...data, receiveEscalations: value })} />
          </Card>
        </>
      )}
    </Screen>
  );
}
