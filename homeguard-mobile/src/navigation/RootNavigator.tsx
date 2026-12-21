import Ionicons from '@expo/vector-icons/Ionicons';
import { createBottomTabNavigator } from '@react-navigation/bottom-tabs';
import { createNavigationContainerRef, DarkTheme, DefaultTheme, NavigationContainer } from '@react-navigation/native';
import { createNativeStackNavigator } from '@react-navigation/native-stack';

import { Loading, Screen, type IconName } from '../components/ui';
import { ActivityScreen } from '../features/activities/ActivityScreen';
import { StartActivityScreen } from '../features/activities/StartActivityScreen';
import { LoginScreen, RegisterScreen, ResetPasswordScreen, WelcomeScreen } from '../features/auth/AuthScreens';
import { ChecklistsScreen } from '../features/checklists/ChecklistsScreen';
import { ChecklistItemsScreen, NewChecklistScreen } from '../features/checklists/EditScreens';
import { SessionScreen } from '../features/checklists/SessionScreen';
import { VacationScreen } from '../features/checklists/VacationScreen';
import { HomeScreen } from '../features/dashboard/HomeScreen';
import { HistoryScreen } from '../features/history/HistoryScreen';
import { FamilyScreen } from '../features/household/FamilyScreen';
import { HouseholdSetupScreen } from '../features/household/HouseholdSetupScreen';
import { InviteScreen } from '../features/household/InviteScreen';
import { HealthCheckScreen } from '../features/settings/HealthCheckScreen';
import { AlertPreferencesScreen, ProfileScreen, SettingsScreen } from '../features/settings/SettingsScreens';
import { useSession } from '../state/session';
import { useTheme } from '../theme/theme';
import type { RootParams, TabParams } from './types';

const Stack = createNativeStackNavigator<RootParams>();
const Tab = createBottomTabNavigator<TabParams>();

export const navigationRef = createNavigationContainerRef<RootParams>();

const TAB_ICONS: Record<keyof TabParams, IconName> = {
  Home: 'home-outline',
  Checklists: 'checkbox-outline',
  Family: 'people-outline',
  History: 'time-outline',
  Settings: 'settings-outline',
};

function Tabs() {
  const { colors } = useTheme();
  return (
    <Tab.Navigator
      screenOptions={({ route }) => ({
        tabBarActiveTintColor: colors.primary,
        tabBarInactiveTintColor: colors.muted,
        tabBarIcon: ({ color, size }) => <Ionicons name={TAB_ICONS[route.name]} color={color} size={size} />,
      })}
    >
      <Tab.Screen name="Home" component={HomeScreen} options={{ headerShown: false }} />
      <Tab.Screen name="Checklists" component={ChecklistsScreen} />
      <Tab.Screen name="Family" component={FamilyScreen} />
      <Tab.Screen name="History" component={HistoryScreen} />
      <Tab.Screen name="Settings" component={SettingsScreen} />
    </Tab.Navigator>
  );
}

export function RootNavigator({ onReady }: { onReady: () => void }) {
  const { colors, isDark } = useTheme();
  const { status, householdId } = useSession();
  if (status === 'loading') return <Screen top><Loading /></Screen>;
  const base = isDark ? DarkTheme : DefaultTheme;
  const theme = {
    ...base,
    colors: { ...base.colors, primary: colors.primary, background: colors.background, card: colors.card, text: colors.text, border: colors.border },
  };
  return (
    <NavigationContainer ref={navigationRef} theme={theme} onReady={onReady}>
      <Stack.Navigator>
        {status === 'signedOut' ? (
          <>
            <Stack.Screen name="Welcome" component={WelcomeScreen} options={{ headerShown: false }} />
            <Stack.Screen name="Login" component={LoginScreen} options={{ title: 'Sign in' }} />
            <Stack.Screen name="Register" component={RegisterScreen} options={{ title: 'Create account' }} />
            <Stack.Screen name="ResetPassword" component={ResetPasswordScreen} options={{ title: 'Reset password' }} />
          </>
        ) : householdId === null ? (
          <Stack.Screen name="HouseholdSetup" component={HouseholdSetupScreen} options={{ headerShown: false }} />
        ) : (
          <>
            <Stack.Screen name="Tabs" component={Tabs} options={{ headerShown: false }} />
            <Stack.Screen name="StartActivity" component={StartActivityScreen} options={{ title: 'New reminder' }} />
            <Stack.Screen name="Activity" component={ActivityScreen} options={{ title: 'Reminder' }} />
            <Stack.Screen name="ChecklistSession" component={SessionScreen} options={{ title: 'Checklist' }} />
            <Stack.Screen name="ChecklistItems" component={ChecklistItemsScreen} options={{ title: 'Edit items' }} />
            <Stack.Screen name="NewChecklist" component={NewChecklistScreen} options={{ title: 'New checklist' }} />
            <Stack.Screen name="Vacation" component={VacationScreen} options={{ title: 'Vacation mode' }} />
            <Stack.Screen name="Invite" component={InviteScreen} options={{ title: 'Invite' }} />
            <Stack.Screen name="AlertPreferences" component={AlertPreferencesScreen} options={{ title: 'Family alerts' }} />
            <Stack.Screen name="HealthCheck" component={HealthCheckScreen} options={{ title: 'Reminder check' }} />
            <Stack.Screen name="Profile" component={ProfileScreen} options={{ title: 'Profile' }} />
          </>
        )}
      </Stack.Navigator>
    </NavigationContainer>
  );
}
