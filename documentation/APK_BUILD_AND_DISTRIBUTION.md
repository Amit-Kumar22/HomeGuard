# APK build and distribution

## Signing key

The key is in `~/.homeguard/homeguard-release.jks`, with its password in `homeguard-release.password` beside it. Neither is in Git.

**Copy both files somewhere safe, such as a USB drive.** Without them no update can be installed over the existing app. Everyone would have to uninstall it and lose the reminders on their phone.

## Build

Needs Java 21, the Android SDK, and `google-services.json` in `homeguard-mobile/`.

```sh
cd homeguard-mobile
API_URL=https://HOST scripts/build-apk.sh
```

The result is `dist/HomeGuard-<version>.apk`. The server address is fixed inside the APK, so a new address needs a new APK.

## Update

1. Raise `version` in `package.json`.
2. Raise `versionCode` in `app.config.ts` by one. Android refuses an update otherwise.
3. Build, install over the old version on one phone, check that you are still signed in, then share.

## Install from WhatsApp

1. Send the APK as a **document**.
2. Open it on the phone. Android asks to allow installs from WhatsApp: allow it, go back, tap Install.
3. Play Protect may warn about an unknown app. Continue only if the file came directly from you.
4. Open HomeGuard, register with the invitation code, and fix everything shown in **Settings > Reminder check**.
5. Turn off "Allow from this source" for WhatsApp again.

## Android developer verification

Google plans to extend developer verification to all apps on certified Android phones during 2027. A free limited account covers up to 50 devices without government ID. Register the package name and signing key before then: https://developer.android.com/developer-verification

## Phone test checklist

Mark a line only after trying it on a real phone. Start a 1-minute reminder each time.

- [ ] A new install asks for notification permission before the first reminder, and that reminder rings
- [ ] Rings with the app open
- [ ] Rings with the app in the background and the screen locked
- [ ] Rings after swiping the app away
- [ ] Rings after a restart, without opening the app
- [ ] The Hindi voice repeats for up to a minute and stops on Done
- [ ] Rings with the phone set to vibrate
- [ ] Rings in flight mode
- [ ] Rings with battery saver on
- [ ] Done on the notification stops all later reminders, also after swiping the app away
- [ ] Snooze on the notification rings again after 5 minutes
- [ ] Tapping the notification opens the reminder
- [ ] With notifications blocked, the home screen shows a warning
- [ ] A second phone gets a family alert when nobody confirms
- [ ] Done on the second phone stops the first one
- [ ] The password reset email arrives
- [ ] A daily checklist alarm set 2 minutes ahead rings with the night or leaving home voice
- [ ] Tapping the checklist alarm opens the checklist, and Finish stops the later rings that day
- [ ] The checklist alarm rings again the next day, without opening the app
