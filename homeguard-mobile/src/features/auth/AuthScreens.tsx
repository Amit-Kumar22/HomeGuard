import { useNavigation } from '@react-navigation/native';
import { useMutation } from '@tanstack/react-query';
import { getCalendars } from 'expo-localization';
import { useState } from 'react';
import { View } from 'react-native';

import { Button, Card, ErrorNote, Field, Icon, SafetyNote, Screen, Txt } from '../../components/ui';
import { publicRequest } from '../../services/api';
import { ApiFailure } from '../../services/errors';
import { authRequest, useSession } from '../../state/session';
import { space } from '../../theme/theme';

const PASSWORD_HINT = 'At least 10 characters';

function fieldError(error: unknown, ...fields: string[]): string | undefined {
  return error instanceof ApiFailure
    ? error.fieldErrors.find((e) => fields.includes(e.field))?.message
    : undefined;
}

function generalError(error: unknown): string | null {
  if (!error) return null;
  if (error instanceof ApiFailure) return error.fieldErrors.length ? null : error.message;
  return 'Something went wrong. Please try again.';
}

export function WelcomeScreen() {
  const navigation = useNavigation();
  return (
    <Screen top>
      <View style={{ alignItems: 'center', gap: space.md, paddingTop: space.xxl }}>
        <Icon name="home" size={72} />
        <Txt variant="title" center>HomeGuard</Txt>
        <Txt color="muted" center>Home-safety reminders for your family</Txt>
      </View>
      <SafetyNote />
      <View style={{ gap: space.md }}>
        <Button title="Sign in" large onPress={() => navigation.navigate('Login')} />
        <Button title="Create an account" kind="secondary" large onPress={() => navigation.navigate('Register')} />
      </View>
    </Screen>
  );
}

export function LoginScreen() {
  const navigation = useNavigation();
  const signIn = useSession((s) => s.signIn);
  const [identifier, setIdentifier] = useState('');
  const [password, setPassword] = useState('');
  const login = useMutation({
    mutationFn: async () => signIn(await authRequest('/auth/login', { identifier, password })),
  });
  const message = generalError(login.error);
  return (
    <Screen>
      <View style={{ gap: space.lg }}>
        <Field label="Email or mobile number" value={identifier} onChangeText={setIdentifier}
          autoCapitalize="none" autoComplete="username" keyboardType="email-address" />
        <Field label="Password" value={password} onChangeText={setPassword} secureTextEntry autoComplete="current-password" />
        {message && <ErrorNote message={message} />}
        <Button title="Sign in" large busy={login.isPending} disabled={!identifier.trim() || !password}
          onPress={() => login.mutate()} />
        <Button title="Forgot password?" kind="plain" onPress={() => navigation.navigate('ResetPassword')} />
      </View>
    </Screen>
  );
}

export function RegisterScreen() {
  const signIn = useSession((s) => s.signIn);
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [mobile, setMobile] = useState('');
  const [password, setPassword] = useState('');
  const [accessCode, setAccessCode] = useState('');
  const register = useMutation({
    mutationFn: async () =>
      signIn(
        await authRequest('/auth/register', {
          name,
          email: email.trim() || null,
          mobile: mobile.trim() || null,
          password,
          accessCode,
          timezone: getCalendars()[0]?.timeZone ?? 'Asia/Kolkata',
        }),
      ),
  });
  const { error } = register;
  const message = generalError(error);
  return (
    <Screen>
      <View style={{ gap: space.lg }}>
        <Field label="Invitation code" value={accessCode} onChangeText={setAccessCode} autoCapitalize="none"
          autoCorrect={false} hint="Ask the family member who set up HomeGuard" error={fieldError(error, 'accessCode')} />
        <Field label="Your name" value={name} onChangeText={setName} autoComplete="name" error={fieldError(error, 'name')} />
        <Field label="Email" value={email} onChangeText={setEmail} autoCapitalize="none" autoComplete="email"
          keyboardType="email-address" hint="Needed to reset a forgotten password"
          error={fieldError(error, 'email', 'contactGiven')} />
        <Field label="Mobile number (optional)" value={mobile} onChangeText={setMobile} autoComplete="tel"
          keyboardType="phone-pad" error={fieldError(error, 'mobile', 'mobileValid')} />
        <Field label="Password" value={password} onChangeText={setPassword} secureTextEntry autoComplete="new-password"
          hint={PASSWORD_HINT} error={fieldError(error, 'password', 'passwordWithinLimit')} />
        {message && <ErrorNote message={message} />}
        <Button title="Create account" large busy={register.isPending}
          disabled={!name.trim() || !accessCode.trim() || !(email.trim() || mobile.trim()) || password.length < 10}
          onPress={() => register.mutate()} />
      </View>
    </Screen>
  );
}

export function ResetPasswordScreen() {
  const navigation = useNavigation();
  const [email, setEmail] = useState('');
  const [resetCode, setResetCode] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const send = useMutation({
    mutationFn: () => publicRequest({ method: 'POST', url: '/auth/password-reset/request', data: { email: email.trim() } }),
  });
  const reset = useMutation({
    mutationFn: () =>
      publicRequest({ method: 'POST', url: '/auth/password-reset', data: { email: email.trim(), resetCode, newPassword } }),
  });
  if (reset.isSuccess) {
    return (
      <Screen>
        <Card tone="primarySoft"><Txt>Your password is changed. Sign in with the new one.</Txt></Card>
        <Button title="Go to sign in" large onPress={() => navigation.navigate('Login')} />
      </Screen>
    );
  }
  const message = generalError(send.error ?? reset.error);
  return (
    <Screen>
      <View style={{ gap: space.lg }}>
        <Field label="Email" value={email} onChangeText={setEmail} autoCapitalize="none" autoComplete="email"
          keyboardType="email-address" editable={!send.isSuccess} error={fieldError(send.error, 'email')} />
        {send.isSuccess && (
          <>
            <Card tone="primarySoft">
              <Txt variant="small">If this email has an account, a 6-digit code is on its way. Check spam too.</Txt>
            </Card>
            <Field label="Code" value={resetCode} onChangeText={setResetCode} keyboardType="number-pad" maxLength={6}
              autoComplete="one-time-code" error={fieldError(reset.error, 'resetCode')} />
            <Field label="New password" value={newPassword} onChangeText={setNewPassword} secureTextEntry
              autoComplete="new-password" hint={PASSWORD_HINT}
              error={fieldError(reset.error, 'newPassword', 'newPasswordWithinLimit')} />
          </>
        )}
        {message && <ErrorNote message={message} />}
        {send.isSuccess ? (
          <Button title="Change password" large busy={reset.isPending}
            disabled={resetCode.length !== 6 || newPassword.length < 10} onPress={() => reset.mutate()} />
        ) : (
          <Button title="Email me a code" large busy={send.isPending} disabled={!email.trim()} onPress={() => send.mutate()} />
        )}
      </View>
    </Screen>
  );
}
