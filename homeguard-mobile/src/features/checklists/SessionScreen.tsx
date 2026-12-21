import { useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import { Alert, Pressable, View } from 'react-native';

import { dayAndTime } from '../../components/format';
import { Button, Card, ErrorNote, Fill, Icon, Loading, Row, SafetyNote, Screen, Section, Txt } from '../../components/ui';
import type { RootParams } from '../../navigation/types';
import { radius, space, useTheme } from '../../theme/theme';
import { useChecklistSession, useFinishSession, useMarkItem, type ChecklistSession } from './api';

export function Progress({ session }: { session: ChecklistSession }) {
  const { colors } = useTheme();
  const done = session.responses.filter((r) => r.checked).length;
  const percent = session.responses.length ? Math.floor((done * 100) / session.responses.length) : 0;
  return (
    <View accessible accessibilityLabel={`${percent} percent ticked`} style={{ gap: space.xs }}>
      <Txt variant="label">{`${done} of ${session.responses.length} ticked (${percent}%)`}</Txt>
      <View style={{ height: 10, borderRadius: radius.pill, backgroundColor: colors.primarySoft }}>
        <View style={{ width: `${percent}%`, height: 10, borderRadius: radius.pill, backgroundColor: colors.primary }} />
      </View>
    </View>
  );
}

export function SessionItems({ session }: { session: ChecklistSession }) {
  const mark = useMarkItem(session.id);
  const locked = session.status === 'COMPLETED';
  return (
    <View style={{ gap: space.sm }}>
      {mark.isError && <ErrorNote message={mark.error.message} />}
      {session.responses.map((item) => (
        <Pressable
          key={item.id}
          accessibilityRole="checkbox"
          accessibilityState={{ checked: item.checked, disabled: locked }}
          accessibilityLabel={item.text}
          disabled={locked}
          onPress={() => mark.mutate({ id: item.id, checked: !item.checked })}
        >
          <Card tone={item.checked ? 'primarySoft' : 'card'}>
            <Row>
              <Icon name={item.checked ? 'checkbox' : 'square-outline'} size={28} color={item.checked ? 'primary' : 'muted'} />
              <Fill>
                <Txt>{item.text}</Txt>
                {item.checkedBy && item.checked && <Txt variant="small" color="muted">{`Ticked by ${item.checkedBy}`}</Txt>}
              </Fill>
            </Row>
          </Card>
        </Pressable>
      ))}
    </View>
  );
}

export function SessionScreen() {
  const { sessionId } = useRoute<RouteProp<RootParams, 'ChecklistSession'>>().params;
  const navigation = useNavigation();
  const session = useChecklistSession(sessionId);
  const finish = useFinishSession(sessionId);
  if (!session.data) {
    return (
      <Screen>
        {session.isError ? <ErrorNote message={session.error.message} onRetry={() => void session.refetch()} /> : <Loading />}
      </Screen>
    );
  }
  const { data } = session;
  const missed = data.responses.filter((r) => !r.checked);
  const done = () => {
    if (missed.length === 0) return finish.mutate();
    Alert.alert(`${missed.length} not ticked`, missed.map((r) => `• ${r.text}`).join('\n'), [
      { text: 'Go back', style: 'cancel' },
      { text: 'Finish anyway', onPress: () => finish.mutate() },
    ]);
  };
  return (
    <Screen refreshing={session.isRefetching} onRefresh={() => void session.refetch()}>
      <Card>
        <Txt variant="title">{data.title}</Txt>
        <Txt variant="small" color="muted">{`Started ${dayAndTime(data.startedAt)} by ${data.startedBy}`}</Txt>
        <Progress session={data} />
      </Card>
      {data.status === 'COMPLETED' && (
        <Card tone={missed.length ? 'warningSoft' : 'primarySoft'}>
          <Txt variant="label">{missed.length ? `Finished with ${missed.length} not ticked` : 'Everything was ticked'}</Txt>
          {data.completedAt && <Txt variant="small">{dayAndTime(data.completedAt)}</Txt>}
        </Card>
      )}
      <Section title="Items"><SessionItems session={data} /></Section>
      {finish.isError && <ErrorNote message={finish.error.message} />}
      {data.status === 'IN_PROGRESS' ? (
        <Button title="Finish" large busy={finish.isPending} onPress={done} />
      ) : (
        <Button title="Close" kind="secondary" onPress={() => navigation.goBack()} />
      )}
      <SafetyNote compact />
    </Screen>
  );
}
