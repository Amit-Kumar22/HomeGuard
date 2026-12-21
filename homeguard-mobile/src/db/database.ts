import { openDatabaseSync, type SQLiteDatabase } from 'expo-sqlite';

let database: SQLiteDatabase | null = null;

/** Also opened by the background task, which runs without any screen. */
export function db(): SQLiteDatabase {
  if (!database) {
    database = openDatabaseSync('homeguard.db');
    database.execSync(`
      PRAGMA journal_mode = WAL;
      PRAGMA busy_timeout = 3000;
      CREATE TABLE IF NOT EXISTS activities (
        client_id TEXT PRIMARY KEY NOT NULL,
        data TEXT NOT NULL
      );
      CREATE TABLE IF NOT EXISTS outbox (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        client_id TEXT NOT NULL,
        operation TEXT NOT NULL
      );
      CREATE TABLE IF NOT EXISTS settings (
        key TEXT PRIMARY KEY NOT NULL,
        value TEXT NOT NULL
      );
    `);
  }
  return database;
}

export function readSetting<T>(key: string): T | null {
  const row = db().getFirstSync<{ value: string }>('SELECT value FROM settings WHERE key = ?', key);
  return row ? (JSON.parse(row.value) as T) : null;
}

export function writeSetting(key: string, value: unknown): void {
  db().runSync('INSERT OR REPLACE INTO settings (key, value) VALUES (?, ?)', key, JSON.stringify(value));
}
