import { useEffect, useState } from 'react';

/** Re-renders regularly so elapsed and remaining times stay current. */
export function useNow(everyMs = 1000): number {
  const [now, setNow] = useState(Date.now());
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), everyMs);
    return () => clearInterval(timer);
  }, [everyMs]);
  return now;
}

export function duration(ms: number): string {
  const total = Math.max(0, Math.floor(ms / 1000));
  const hours = Math.floor(total / 3600);
  const minutes = Math.floor((total % 3600) / 60);
  const seconds = String(total % 60).padStart(2, '0');
  return hours ? `${hours}:${String(minutes).padStart(2, '0')}:${seconds}` : `${minutes}:${seconds}`;
}

/** Server times are UTC; Date shows them in the phone's own timezone. */
export function clockTime(value: string | number): string {
  return new Date(value).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
}

export function dayAndTime(value: string | number): string {
  const date = new Date(value);
  const today = new Date().toDateString() === date.toDateString();
  return today
    ? `Today, ${clockTime(value)}`
    : `${date.toLocaleDateString([], { day: 'numeric', month: 'short' })}, ${clockTime(value)}`;
}
