import Ionicons from '@expo/vector-icons/Ionicons';
import { useState, type ComponentProps, type ReactNode } from 'react';
import {
  ActivityIndicator,
  KeyboardAvoidingView,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Switch,
  Text,
  TextInput,
  View,
  type StyleProp,
  type TextInputProps,
  type ViewStyle,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { radius, space, useTheme, type Colors } from '../theme/theme';

export type IconName = ComponentProps<typeof Ionicons>['name'];

const TEXT = {
  title: { fontSize: 26, fontWeight: '700', lineHeight: 32 },
  heading: { fontSize: 18, fontWeight: '700', lineHeight: 24 },
  body: { fontSize: 16, lineHeight: 22 },
  label: { fontSize: 14, fontWeight: '600', lineHeight: 20 },
  small: { fontSize: 14, lineHeight: 20 },
} as const;

export function Txt({
  variant = 'body',
  color = 'text',
  center,
  children,
  numberOfLines,
}: {
  variant?: keyof typeof TEXT;
  color?: keyof Colors;
  center?: boolean;
  children: ReactNode;
  numberOfLines?: number;
}) {
  const { colors } = useTheme();
  return (
    <Text
      accessibilityRole={variant === 'title' || variant === 'heading' ? 'header' : undefined}
      numberOfLines={numberOfLines}
      style={[TEXT[variant], { color: colors[color] }, center && { textAlign: 'center' }]}
    >
      {children}
    </Text>
  );
}

export function Icon({ name, size = 22, color = 'primary' }: { name: IconName; size?: number; color?: keyof Colors }) {
  const { colors } = useTheme();
  return <Ionicons name={name} size={size} color={colors[color]} />;
}

/** Page with scrolling, keyboard handling and optional pull to refresh. */
export function Screen({
  children,
  top = false,
  refreshing,
  onRefresh,
}: {
  children: ReactNode;
  /** Set on screens without a navigation header. */
  top?: boolean;
  refreshing?: boolean;
  onRefresh?: () => void;
}) {
  const { colors } = useTheme();
  return (
    <SafeAreaView
      edges={top ? ['top', 'left', 'right'] : ['left', 'right']}
      style={{ flex: 1, backgroundColor: colors.background }}
    >
      <KeyboardAvoidingView behavior="padding" style={{ flex: 1 }}>
        <ScrollView
          contentContainerStyle={styles.screen}
          keyboardShouldPersistTaps="handled"
          refreshControl={
            onRefresh && <RefreshControl refreshing={refreshing ?? false} onRefresh={onRefresh} />
          }
        >
          {children}
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

export function Card({
  children,
  onPress,
  tone = 'card',
  label,
  style,
}: {
  children: ReactNode;
  onPress?: () => void;
  tone?: 'card' | 'primarySoft' | 'warningSoft' | 'dangerSoft';
  label?: string;
  style?: StyleProp<ViewStyle>;
}) {
  const { colors } = useTheme();
  const look = [
    styles.card,
    { backgroundColor: colors[tone], borderColor: tone === 'card' ? colors.border : colors[tone] },
    style,
  ];
  if (!onPress) return <View style={look}>{children}</View>;
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={label}
      onPress={onPress}
      style={({ pressed }) => [look, pressed && styles.pressed]}
    >
      {children}
    </Pressable>
  );
}

export function Row({ children, gap = space.md, wrap }: { children: ReactNode; gap?: number; wrap?: boolean }) {
  return <View style={[styles.row, { gap }, wrap && { flexWrap: 'wrap' }]}>{children}</View>;
}

export function Fill({ children }: { children?: ReactNode }) {
  return <View style={{ flex: 1, gap: 2 }}>{children}</View>;
}

export function Button({
  title,
  onPress,
  kind = 'primary',
  icon,
  busy,
  disabled,
  large,
}: {
  title: string;
  onPress: () => void;
  kind?: 'primary' | 'secondary' | 'danger' | 'plain';
  icon?: IconName;
  busy?: boolean;
  disabled?: boolean;
  large?: boolean;
}) {
  const { colors } = useTheme();
  const look = {
    primary: { back: colors.primary, front: 'onPrimary' },
    secondary: { back: colors.primarySoft, front: 'primary' },
    danger: { back: colors.dangerSoft, front: 'danger' },
    plain: { back: 'transparent', front: 'primary' },
  }[kind] as { back: string; front: keyof Colors };
  const off = busy || disabled;
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityState={{ disabled: off, busy }}
      disabled={off}
      onPress={onPress}
      style={({ pressed }) => [
        styles.button,
        large && { minHeight: 64 },
        { backgroundColor: look.back },
        pressed && styles.pressed,
        off && { opacity: 0.55 },
      ]}
    >
      {busy ? <ActivityIndicator color={colors[look.front]} /> : icon && <Icon name={icon} color={look.front} />}
      <Text style={[large ? TEXT.heading : TEXT.label, { color: colors[look.front], fontSize: large ? 20 : 16 }]}>
        {title}
      </Text>
    </Pressable>
  );
}

export function Field({ label, error, hint, ...input }: TextInputProps & { label: string; error?: string; hint?: string }) {
  const { colors } = useTheme();
  const [hidden, setHidden] = useState(input.secureTextEntry ?? false);
  return (
    <View style={{ gap: space.xs }}>
      <Txt variant="label">{label}</Txt>
      <View style={[styles.input, { backgroundColor: colors.card, borderColor: error ? colors.danger : colors.border }]}>
        <TextInput
          accessibilityLabel={label}
          placeholderTextColor={colors.muted}
          {...input}
          secureTextEntry={hidden}
          style={[TEXT.body, { color: colors.text, flex: 1, paddingVertical: space.md }]}
        />
        {input.secureTextEntry && (
          <Pressable
            accessibilityRole="button"
            accessibilityLabel={hidden ? 'Show password' : 'Hide password'}
            hitSlop={12}
            onPress={() => setHidden(!hidden)}
          >
            <Icon name={hidden ? 'eye-outline' : 'eye-off-outline'} color="muted" />
          </Pressable>
        )}
      </View>
      {error ? <Txt variant="small" color="danger">{error}</Txt> : hint && <Txt variant="small" color="muted">{hint}</Txt>}
    </View>
  );
}

export function Chips<T extends string | number>({
  options,
  value,
  onChange,
}: {
  options: { value: T; label: string }[];
  value: T | null;
  onChange: (value: T) => void;
}) {
  const { colors } = useTheme();
  return (
    <Row gap={space.sm} wrap>
      {options.map((option) => {
        const selected = option.value === value;
        return (
          <Pressable
            key={option.value}
            accessibilityRole="radio"
            accessibilityState={{ selected }}
            onPress={() => onChange(option.value)}
            style={[
              styles.chip,
              {
                backgroundColor: selected ? colors.primary : colors.card,
                borderColor: selected ? colors.primary : colors.border,
              },
            ]}
          >
            <Txt variant="label" color={selected ? 'onPrimary' : 'text'}>{option.label}</Txt>
          </Pressable>
        );
      })}
    </Row>
  );
}

export function Toggle({
  title,
  detail,
  value,
  onChange,
}: {
  title: string;
  detail?: string;
  value: boolean;
  onChange: (value: boolean) => void;
}) {
  const { colors } = useTheme();
  return (
    <Row>
      <Fill>
        <Txt variant="label">{title}</Txt>
        {detail && <Txt variant="small" color="muted">{detail}</Txt>}
      </Fill>
      <Switch
        accessibilityLabel={title}
        value={value}
        onValueChange={onChange}
        trackColor={{ true: colors.primary, false: colors.border }}
      />
    </Row>
  );
}

export function Section({ title, action, children }: { title: string; action?: ReactNode; children: ReactNode }) {
  return (
    <View style={{ gap: space.md }}>
      <Row>
        <Fill><Txt variant="heading">{title}</Txt></Fill>
        {action}
      </Row>
      {children}
    </View>
  );
}

export function Empty({ icon, title, detail }: { icon: IconName; title: string; detail?: string }) {
  return (
    <Card style={{ alignItems: 'center', paddingVertical: space.xl }}>
      <Icon name={icon} size={32} color="muted" />
      <Txt variant="label" center>{title}</Txt>
      {detail && <Txt variant="small" color="muted" center>{detail}</Txt>}
    </Card>
  );
}

export function Loading() {
  const { colors } = useTheme();
  return <ActivityIndicator accessibilityLabel="Loading" size="large" color={colors.primary} style={{ padding: space.xl }} />;
}

export function ErrorNote({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return (
    <Card tone="dangerSoft">
      <View accessibilityLiveRegion="polite"><Txt variant="small" color="danger">{message}</Txt></View>
      {onRetry && <Button title="Try again" kind="danger" icon="refresh" onPress={onRetry} />}
    </Card>
  );
}

export function SafetyNote({ compact }: { compact?: boolean }) {
  return (
    <Card tone="warningSoft">
      <Row>
        <Icon name="warning-outline" color="warning" />
        <Fill>
          <Txt variant="small" color="warning">
            {compact
              ? 'This is only a reminder. Always check in person.'
              : 'HomeGuard only sends reminders. It cannot tell whether gas or an appliance is on. Always check in person and never leave cooking unattended.'}
          </Txt>
        </Fill>
      </Row>
    </Card>
  );
}

const styles = StyleSheet.create({
  screen: { padding: space.lg, gap: space.xl, paddingBottom: space.xxl * 2 },
  card: { borderRadius: radius.lg, borderWidth: 1, padding: space.lg, gap: space.sm },
  row: { flexDirection: 'row', alignItems: 'center' },
  button: {
    minHeight: 48,
    borderRadius: radius.md,
    paddingHorizontal: space.lg,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: space.sm,
  },
  input: { flexDirection: 'row', alignItems: 'center', borderWidth: 1, borderRadius: radius.md, paddingHorizontal: space.md },
  chip: { minHeight: 44, borderRadius: radius.pill, borderWidth: 1, paddingHorizontal: space.lg, justifyContent: 'center' },
  pressed: { opacity: 0.75 },
});
