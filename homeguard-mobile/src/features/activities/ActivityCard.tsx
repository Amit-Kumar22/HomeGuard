import { useNavigation } from '@react-navigation/native';
import { View } from 'react-native';

import { clockTime, duration } from '../../components/format';
import { Button, Card, Fill, Icon, Row, Txt } from '../../components/ui';
import { actOnActivity } from './actions';
import { nextReminderAt, statusAt } from './lifecycle';
import type { LocalActivity } from './types';

export function reminderText(activity: LocalActivity, now: number): string {
  const next = nextReminderAt(activity, now);
  if (!next) return 'Reminders have ended. Still waiting for confirmation.';
  const label = statusAt(activity, now) === 'SNOOZED' ? 'Snoozed until' : 'Next reminder';
  return `${label} ${clockTime(next)} (in ${duration(next - now)})`;
}

export function ActivityCard({ activity, now }: { activity: LocalActivity; now: number }) {
  const navigation = useNavigation();
  const due = now >= Date.parse(activity.firstReminderAt);
  return (
    <Card
      tone={due ? 'warningSoft' : 'card'}
      label={`${activity.title}, open details`}
      onPress={() => navigation.navigate('Activity', { clientId: activity.clientId })}
    >
      <Row>
        <Icon name={due ? 'notifications' : 'timer-outline'} color={due ? 'warning' : 'primary'} />
        <Fill>
          <Txt variant="heading" numberOfLines={2}>{activity.title}</Txt>
          <Txt variant="small" color="muted">
            {`Started ${duration(now - Date.parse(activity.startedAt))} ago by ${activity.startedBy.name}`}
          </Txt>
        </Fill>
      </Row>
      <Txt variant="small">{reminderText(activity, now)}</Txt>
      <Row>
        <View style={{ flex: 2 }}>
          <Button title="Done, I checked" icon="checkmark"
            onPress={() => void actOnActivity(activity.clientId, { type: 'complete' })} />
        </View>
        <View style={{ flex: 1 }}>
          <Button title="+5 min" kind="secondary"
            onPress={() => void actOnActivity(activity.clientId, { type: 'snooze', minutes: 5 })} />
        </View>
      </Row>
    </Card>
  );
}
