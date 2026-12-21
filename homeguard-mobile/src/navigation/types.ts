import type { NavigatorScreenParams } from '@react-navigation/native';

export type TabParams = {
  Home: undefined;
  Checklists: undefined;
  Family: undefined;
  History: undefined;
  Settings: undefined;
};

export type RootParams = {
  Welcome: undefined;
  Login: undefined;
  Register: undefined;
  ResetPassword: undefined;
  HouseholdSetup: undefined;
  Tabs: NavigatorScreenParams<TabParams> | undefined;
  StartActivity: { templateId?: number } | undefined;
  Activity: { clientId: string };
  ChecklistSession: { sessionId: number };
  ChecklistItems: { checklistId: number };
  NewChecklist: undefined;
  Vacation: undefined;
  Invite: undefined;
  AlertPreferences: undefined;
  HealthCheck: undefined;
  Profile: undefined;
};

declare global {
  namespace ReactNavigation {
    interface RootParamList extends RootParams {}
  }
}
