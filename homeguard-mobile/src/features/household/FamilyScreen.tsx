import { useNavigation } from '@react-navigation/native';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { Alert } from 'react-native';

import { Button, Card, ErrorNote, Fill, Icon, Loading, Row, Screen, Section, Txt } from '../../components/ui';
import { request } from '../../services/api';
import { useSession } from '../../state/session';
import { ROLE_LABEL, useHousehold, useHouseholds, useMembers, type Member, type Role } from './api';

export function FamilyScreen() {
  const navigation = useNavigation();
  const queries = useQueryClient();
  const { user, householdId, selectHousehold } = useSession();
  const id = householdId!;
  const households = useHouseholds();
  const household = useHousehold(id);
  const members = useMembers(id);
  const myRole = household?.myRole;
  const change = useMutation({
    mutationFn: (config: { method: string; url: string; data?: object }) => request(config),
    onSettled: () => {
      void queries.invalidateQueries({ queryKey: ['members', id] });
      void queries.invalidateQueries({ queryKey: ['households'] });
    },
  });
  const base = `/households/${id}`;
  const confirm = (title: string, message: string, action: string, onPress: () => void) =>
    Alert.alert(title, message, [
      { text: 'Go back', style: 'cancel' },
      { text: action, style: 'destructive', onPress },
    ]);
  const manage = (member: Member) => {
    const setRole = (role: Role) =>
      change.mutate({ method: 'PUT', url: `${base}/members/${member.userId}/role`, data: { role } });
    // Android shows at most three buttons in one dialog.
    const options =
      member.role === 'OWNER'
        ? [{ text: 'Make admin', onPress: () => setRole('ADMIN') }]
        : [
            { text: 'Make owner', onPress: () => setRole('OWNER') },
            member.role === 'MEMBER'
              ? { text: 'Make admin', onPress: () => setRole('ADMIN') }
              : { text: 'Make member', onPress: () => setRole('MEMBER') },
          ];
    Alert.alert(member.name, 'Change what this person can do', [...options, { text: 'Close', style: 'cancel' }], {
      cancelable: true,
    });
  };
  const remove = (member: Member) =>
    confirm(`Remove ${member.name}?`, 'They will no longer see this household.', 'Remove', () =>
      change.mutate({ method: 'DELETE', url: `${base}/members/${member.userId}` }),
    );
  const leave = () =>
    confirm(`Leave ${household?.name ?? 'household'}?`, 'You will need a new invitation to come back.', 'Leave', () =>
      change.mutate({ method: 'POST', url: `${base}/leave` }, { onSuccess: () => selectHousehold(null) }),
    );
  const canRemove = (member: Member) =>
    member.userId !== user?.id && (myRole === 'OWNER' || (myRole === 'ADMIN' && member.role === 'MEMBER'));
  return (
    <Screen refreshing={members.isRefetching} onRefresh={() => void members.refetch()}>
      <Txt variant="title">{household?.name ?? 'Your household'}</Txt>
      {(myRole === 'OWNER' || myRole === 'ADMIN') && (
        <Button title="Invite someone" icon="person-add-outline" onPress={() => navigation.navigate('Invite')} />
      )}
      {change.isError && <ErrorNote message={change.error.message} />}
      <Section title="Members">
        {members.isPending && <Loading />}
        {members.isError && <ErrorNote message={members.error.message} onRetry={() => void members.refetch()} />}
        {members.data?.map((member) => (
          <Card key={member.userId}>
            <Row>
              <Icon name="person-circle-outline" size={32} />
              <Fill>
                <Txt variant="label">{member.userId === user?.id ? `${member.name} (you)` : member.name}</Txt>
                <Txt variant="small" color="muted">{ROLE_LABEL[member.role]}</Txt>
              </Fill>
            </Row>
            {member.userId !== user?.id && (
              <Row>
                {myRole === 'OWNER' && <Button title="Change role" kind="secondary" onPress={() => manage(member)} />}
                {canRemove(member) && <Button title="Remove" kind="danger" onPress={() => remove(member)} />}
              </Row>
            )}
          </Card>
        ))}
      </Section>
      {(households.data?.length ?? 0) > 1 && (
        <Button title="Switch household" kind="secondary" onPress={() => selectHousehold(null)} />
      )}
      <Button title="Leave household" kind="danger" busy={change.isPending} onPress={leave} />
    </Screen>
  );
}
