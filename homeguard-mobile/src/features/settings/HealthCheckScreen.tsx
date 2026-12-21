import { randomUUID } from 'expo-crypto';
import * as Notifications from 'expo-notifications';
import { useState } from 'react';

import { Button, Card, ErrorNote, Fill, Icon, Loading, Row, Screen, Section, Txt } from '../../components/ui';
import { registerDevice } from '../../notifications/device';
import { useHealth, type HealthItem } from '../../notifications/health';
import { VOICES } from '../../notifications/voices';

const TEST_DELAY_SECONDS = 15;

export function HealthCheckScreen() {
  const health = useHealth();
  const [testing, setTesting] = useState(false);
  const fix = async (item: HealthItem) => {
    await item.fix().catch(() => undefined);
    await health.refetch();
    // Allowing notifications also makes a push token available.
    await registerDevice().catch(() => undefined);
  };
  const test = async () => {
    await Notifications.scheduleNotificationAsync({
      identifier: `test-${randomUUID()}`,
      content: { title: 'Test reminder', body: 'Reminders can ring on this phone.', sound: 'default' },
      trigger: {
        type: Notifications.SchedulableTriggerInputTypes.DATE,
        date: Date.now() + TEST_DELAY_SECONDS * 1000,
        channelId: VOICES.milk.channelId,
        delivery: 'alarmClock',
      },
    });
    setTesting(true);
  };
  return (
    <Screen refreshing={health.isRefetching} onRefresh={() => void health.refetch()}>
      <Txt color="muted">These phone settings can stop or delay reminders.</Txt>
      {health.isPending && <Loading />}
      {health.isError && <ErrorNote message="Could not read the phone settings." onRetry={() => void health.refetch()} />}
      {health.data?.map((item) => (
        <Card key={item.key} tone={item.ok ? 'card' : 'warningSoft'}>
          <Row>
            <Icon name={item.ok ? 'checkmark-circle' : 'alert-circle'} color={item.ok ? 'primary' : 'warning'} />
            <Fill>
              <Txt variant="label">{item.title}</Txt>
              {!item.ok && <Txt variant="small" color="warning">{item.problem}</Txt>}
            </Fill>
          </Row>
          {!item.ok && (
            <Button title="Fix" kind="secondary" onPress={() => void fix(item)} />
          )}
        </Card>
      ))}
      <Section title="Try it">
        <Button title="Send a test reminder" kind="secondary" icon="notifications-outline" onPress={() => void test()} />
        {testing && <Txt variant="small">{`It should ring in ${TEST_DELAY_SECONDS} seconds. You should hear the milk reminder voice for up to a minute. Not loud enough? Raise the alarm volume.`}</Txt>}
      </Section>
      <Card>
        <Txt variant="label">What HomeGuard cannot control</Txt>
        <Txt variant="small" color="muted">
          Do Not Disturb, a low alarm volume and some phone makers' battery savers can still silence reminders. Force
          stopping HomeGuard removes every reminder until you open it again.
        </Txt>
      </Card>
    </Screen>
  );
}
