import { useColorScheme } from 'react-native';

const light = {
  background: '#F4F7F6',
  card: '#FFFFFF',
  border: '#DCE5E3',
  text: '#10201E',
  muted: '#536663',
  primary: '#0F766E',
  onPrimary: '#FFFFFF',
  primarySoft: '#D9F0ED',
  warning: '#8A4B00',
  warningSoft: '#FDEFD8',
  danger: '#B42318',
  dangerSoft: '#FDE7E5',
};

const dark: typeof light = {
  background: '#0C1514',
  card: '#16211F',
  border: '#2A3937',
  text: '#ECF4F2',
  muted: '#A3B5B2',
  primary: '#4FD1C2',
  onPrimary: '#06201D',
  primarySoft: '#173B37',
  warning: '#F6BE6B',
  warningSoft: '#3A2A12',
  danger: '#FF9A90',
  dangerSoft: '#431B18',
};

export type Colors = typeof light;

export const space = { xs: 4, sm: 8, md: 12, lg: 16, xl: 24, xxl: 32 } as const;
export const radius = { md: 12, lg: 18, pill: 999 } as const;

export function useTheme(): { colors: Colors; isDark: boolean } {
  const isDark = useColorScheme() === 'dark';
  return { colors: isDark ? dark : light, isDark };
}
