import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { Share } from 'react-native';

import { dayAndTime } from '../../components/format';
import { Button, Card, Chips, ErrorNote, Fill, Row, Screen, Section, Txt } from '../../components/ui';
import { request } from '../../services/api';
import { useSession } from '../../state/session';
import { ROLE_LABEL, useHousehold, useInvitations, type Invitation, type Role } from './api';

type Created = Invitation & { code: string };

export function InviteScreen() {
  const queries = useQueryClient();
  const id = useSession((s) => s.householdId)!;
  const household = useHousehold(id);
  const invitations = useInvitations(id, true);
  const [role, setRole] = useState<Role>('MEMBER');
  const refresh = () => queries.invalidateQueries({ queryKey: ['invitations', id] });
  const create = useMutation({
    mutationFn: () => request<Created>({ method: 'POST', url: `/households/${id}/invite`, data: { role } }),
    onSuccess: refresh,
  });
  const revoke = useMutation({
    mutationFn: (invitation: number) =>
      request({ method: 'DELETE', url: `/households/${id}/invitations/${invitation}` }),
    onSettled: refresh,
  });
  const created = create.data;
  const share = (invitation: Created) =>
    Share.share({
      message: `Join "${household?.name ?? 'our household'}" on HomeGuard. Your invitation code is ${invitation.code}. It works once, until ${dayAndTime(invitation.expiresAt)}.`,
    });
  return (
    <Screen>
      {household?.myRole === 'OWNER' && (
        <Section title="Invite as">
          <Chips<Role> options={(['MEMBER', 'ADMIN'] as const).map((value) => ({ value, label: ROLE_LABEL[value] }))}
            value={role} onChange={setRole} />
        </Section>
      )}
      <Button title="Create invitation code" large busy={create.isPending} onPress={() => create.mutate()} />
      {create.isError && <ErrorNote message={create.error.message} />}
      {created && (
        <Card tone="primarySoft">
          <Txt variant="title" center>{created.code}</Txt>
          <Txt variant="small" center>{`Works once, until ${dayAndTime(created.expiresAt)}. It is shown only now.`}</Txt>
          <Button title="Share" icon="share-social-outline" onPress={() => void share(created)} />
        </Card>
      )}
      {!!invitations.data?.length && (
        <Section title="Unused invitations">
          {invitations.data.map((invitation) => (
            <Card key={invitation.id}>
              <Row>
                <Fill>
                  <Txt variant="label">{ROLE_LABEL[invitation.role]}</Txt>
                  <Txt variant="small" color="muted">{`Until ${dayAndTime(invitation.expiresAt)}`}</Txt>
                </Fill>
                <Button title="Revoke" kind="danger" onPress={() => revoke.mutate(invitation.id)} />
              </Row>
            </Card>
          ))}
        </Section>
      )}
    </Screen>
  );
}
