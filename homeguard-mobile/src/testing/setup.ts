/** Replaces native modules with small working versions. SQL runs for real, on Node's SQLite. */
jest.mock('expo-sqlite', () => ({
  openDatabaseSync: () => {
    // eslint-disable-next-line @typescript-eslint/no-require-imports
    const { DatabaseSync } = require('node:sqlite');
    const database = new DatabaseSync(':memory:');
    return {
      execSync: (sql: string) => database.exec(sql),
      runSync: (sql: string, ...args: unknown[]) => database.prepare(sql).run(...args),
      getAllSync: (sql: string, ...args: unknown[]) => database.prepare(sql).all(...args),
      getFirstSync: (sql: string, ...args: unknown[]) => database.prepare(sql).get(...args) ?? null,
      withTransactionSync: (work: () => void) => {
        database.exec('BEGIN');
        try {
          work();
          database.exec('COMMIT');
        } catch (error) {
          database.exec('ROLLBACK');
          throw error;
        }
      },
    };
  },
}));

jest.mock('expo-crypto', () => ({ randomUUID: () => require('node:crypto').randomUUID() }));

jest.mock('expo-secure-store', () => {
  const values = new Map<string, string>();
  return {
    getItemAsync: async (key: string) => values.get(key) ?? null,
    setItemAsync: async (key: string, value: string) => void values.set(key, value),
    deleteItemAsync: async (key: string) => void values.delete(key),
  };
});

jest.mock('expo-constants', () => ({
  __esModule: true,
  default: { expoConfig: { extra: { apiUrl: 'http://test.local' } } },
}));

jest.mock('expo-task-manager', () => ({ defineTask: jest.fn() }));

jest.mock('expo-notifications', () => {
  const alarms = new Map<string, { content: object; trigger: object }>();
  const shown = new Map<string, object>();
  return {
    __alarms: alarms,
    __shown: shown,
    AndroidImportance: { MAX: 7 },
    AndroidAudioUsage: { ALARM: 4 },
    AndroidNotificationVisibility: { PUBLIC: 1 },
    AndroidNotificationPriority: { MAX: 'max' },
    SchedulableTriggerInputTypes: { DATE: 'date' },
    getAllScheduledNotificationsAsync: async () =>
      [...alarms].map(([identifier, request]) => ({ identifier, ...request })),
    scheduleNotificationAsync: jest.fn(
      async ({ identifier, content, trigger }: { identifier: string; content: object; trigger: object }) =>
        void alarms.set(identifier, { content, trigger }),
    ),
    cancelScheduledNotificationAsync: async (id: string) => void alarms.delete(id),
    getPresentedNotificationsAsync: async () =>
      [...shown].map(([identifier, data]) => ({ request: { identifier, content: { data } } })),
    dismissNotificationAsync: async (id: string) => void shown.delete(id),
  };
});
