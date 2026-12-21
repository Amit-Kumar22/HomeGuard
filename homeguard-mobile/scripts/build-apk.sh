#!/bin/bash
# Builds the signed APK for sharing. Usage: API_URL=https://... scripts/build-apk.sh
set -euo pipefail
cd "$(dirname "$0")/.."
: "${API_URL:?Set API_URL to the https address of the server}"
secrets="${HOMEGUARD_SECRETS:-$HOME/.homeguard}"
keystore="$secrets/homeguard-release.jks"
[ -f "$keystore" ] || { echo "Signing key not found: $keystore" >&2; exit 1; }
[ -f google-services.json ] || { echo "google-services.json is missing; family alerts would not work" >&2; exit 1; }
password="$(cat "$secrets/homeguard-release.password")"

export API_URL EAS_BUILD_PROFILE=production NODE_ENV=production
npx expo prebuild --platform android --clean --no-install
# Passed through the environment, so the password is not visible in the process list.
(cd android && env \
  "ORG_GRADLE_PROJECT_android.injected.signing.store.file=$keystore" \
  "ORG_GRADLE_PROJECT_android.injected.signing.store.password=$password" \
  "ORG_GRADLE_PROJECT_android.injected.signing.key.alias=homeguard" \
  "ORG_GRADLE_PROJECT_android.injected.signing.key.password=$password" \
  ./gradlew assembleRelease -PreactNativeArchitectures=arm64-v8a,armeabi-v7a --max-workers=4 --console=plain)

version="$(node -p "require('./package.json').version")"
mkdir -p dist
cp android/app/build/outputs/apk/release/app-release.apk "dist/HomeGuard-$version.apk"
echo "Built dist/HomeGuard-$version.apk"
