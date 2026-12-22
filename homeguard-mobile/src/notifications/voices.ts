/**
 * Spoken reminders. Android fixes a sound per notification channel, so each voice has its own
 * channel. A channel's sound never changes once created: give it a new id to change its sound.
 */
export const VOICES = {
  milk: { channelId: 'voice-milk-1', name: 'Milk', sound: 'voice_milk.mp3' },
  tea: { channelId: 'voice-tea-1', name: 'Tea', sound: 'voice_tea.mp3' },
  food: { channelId: 'voice-food-1', name: 'Food', sound: 'voice_food.mp3' },
  geyser: { channelId: 'voice-geyser-1', name: 'Geyser', sound: 'voice_geyser.mp3' },
  iron: { channelId: 'voice-iron-1', name: 'Iron', sound: 'voice_iron.mp3' },
  heater: { channelId: 'voice-heater-1', name: 'Heater', sound: 'voice_heater.mp3' },
  washing: { channelId: 'voice-washing-1', name: 'Washing machine', sound: 'voice_washing.mp3' },
  gas: { channelId: 'voice-gas-1', name: 'Gas', sound: 'voice_gas.mp3' },
  other: { channelId: 'voice-other-1', name: 'Other reminders', sound: 'voice_reminder.mp3' },
  // Daily checklist alarms. Never picked from an activity title.
  night: { channelId: 'voice-night-1', name: 'Night checklist', sound: 'voice_night.mp3' },
  leaving: { channelId: 'voice-leaving-1', name: 'Leaving home checklist', sound: 'voice_leaving.mp3' },
  checklist: { channelId: 'voice-checklist-1', name: 'Other checklists', sound: 'voice_checklist.mp3' },
} as const;

export type Voice = keyof typeof VOICES;

// The first match wins, so "Milk on Gas" is milk and only an unnamed dish falls through to gas.
const WORDS: [Exclude<Voice, 'night' | 'leaving' | 'checklist'>, RegExp][] = [
  ['milk', /\bmilk\b|\bd(oo|u)dh\b|दूध/i],
  ['tea', /\btea\b|\bcha(i|y|ye)\b|चाय/i],
  ['geyser', /\bge[ey]?[sz]er\b|गीज़र|गीजर/i],
  ['heater', /\bheater\b|हीटर/i],
  ['iron', /\biron\b|\bistr?i\b|इस्त्री/i],
  ['washing', /\bwashing\b|\blaundry\b|\bkapd[ae]\b|कपड़े|वॉशिंग/i],
  ['food', /\bfood\b|\bkhana\b|\bcooking\b|\bsab[jz]i\b|\bdaa?l\b|\bchawal\b|\brice\b|खाना|सब्ज़ी|सब्जी|दाल|चावल/i],
  ['gas', /\bgas\b|\bstove\b|\bchulha\b|गैस|चूल्हा/i],
];

/** Picks the voice from the title, so reminders typed by hand get one too. */
export function voiceFor(title: string): Voice {
  // Composed and decomposed Hindi letters look the same but do not compare as equal.
  const text = title.normalize('NFC');
  return WORDS.find(([, words]) => new RegExp(words.source.normalize('NFC'), words.flags).test(text))?.[0] ?? 'other';
}
