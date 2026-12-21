import { useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import { Alert } from 'react-native';

import { clockTime, dayAndTime, duration, useNow } from '../../components/format';
import { Button, Card, Chips, Empty, SafetyNote, Screen, Section, Txt } from '../../components/ui';
import type { RootParams } from '../../navigation/types';
import { ActivityStatusText } from './ActivityStatusText';
import { reminderText } from './ActivityCard';
import { actOnActivity } from './actions';
import { useActivity } from './hooks';
import { isOpen, nextReminderAt, statusAt } from './lifecycle';

const SNOOZE_OPTIONS = [5, 10, 15, 30].map((value) => ({ value, label: `${value} min` }));

export function ActivityScreen() {
  const { clientId } = useRoute<RouteProp<RootParams, 'Activity'>>().params;
  const navigation = useNavigation();
  const now = useNow();
  const activity = useActivity(clientId);
  if (!activity) {
    return (
      <Screen>
        <Empty icon="timer-outline" title="This activity is no longer on this phone" detail="Finished activities are in History." />
      </Screen>
    );
  }
  const status = statusAt(activity, now);
  const open = isOpen(status);
  const confirmCancel = () =>
    Alert.alert('Cancel this reminder?', 'Reminders stop. This does not mean anything was checked.', [
      { text: 'Keep it', style: 'cancel' },
      {
        text: 'Cancel reminder',
        style: 'destructive',
        onPress: () => void actOnActivity(clientId, { type: 'cancel' }).then(() => navigation.goBack()),
      },
    ]);
  return (
    <Screen>
      <Card>
        <Txt variant="title">{activity.title}</Txt>
        <ActivityStatusText status={status} />
        <Txt color="muted">{`Started by ${activity.startedBy.name} at ${clockTime(activity.startedAt)}`}</Txt>
        {open ? (
          <>
            <Txt>{`Running for ${duration(now - Date.parse(activity.startedAt))}`}</Txt>
            <Txt>{reminderText(activity, now)}</Txt>
          </>
        ) : (
          activity.endedAt && (
            <Txt>{`${dayAndTime(activity.endedAt)}${activity.endedBy ? ` by ${activity.endedBy.name}` : ''}`}</Txt>
          )
        )}
        {!activity.serverId && (
          <Txt variant="small" color="warning">
            Not synced yet. It rings on this phone, but your family cannot be alerted until you are online.
          </Txt>
        )}
        {open && !activity.ringsHere && (
          <Txt variant="small" color="muted">{`Reminders ring on ${activity.startedBy.name}'s phone.`}</Txt>
        )}
      </Card>
      {open && (
        <>
          <Button title="Done, I checked" large icon="checkmark-circle"
            onPress={() => void actOnActivity(clientId, { type: 'complete' }).then(() => navigation.goBack())} />
          <Section title="Remind me later">
            <Chips options={SNOOZE_OPTIONS} value={null}
              onChange={(minutes) => void actOnActivity(clientId, { type: 'snooze', minutes })} />
          </Section>
          {!nextReminderAt(activity, now) && (
            <Button title="Keep reminding" kind="secondary" icon="repeat"
              onPress={() => void actOnActivity(clientId, { type: 'extend' })} />
          )}
          <Button title="Cancel reminder" kind="danger" onPress={confirmCancel} />
        </>
      )}
      <SafetyNote />
    </Screen>
  );
}
