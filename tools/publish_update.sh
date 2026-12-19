#!/usr/bin/env bash
# Build the release APK and deploy it to the Cloudflare update site, where the launcher's "Check for update" finds it.
# Bump versionCode in android/app/build.gradle.kts first.
set -e
cd "$(dirname "$0")/../android"
SDK=${ANDROID_HOME:-$ANDROID_SDK_ROOT}
./gradlew assembleRelease -q
APK=app/build/outputs/apk/release/app-release.apk
AAPT2=$(ls "$SDK"/build-tools/*/aapt2* | tail -1)
BADGE=$("$AAPT2" dump badging $APK | head -1)
CODE=$(echo "$BADGE" | sed -E "s/.*versionCode='([0-9]+)'.*/\1/")
NAME=$(echo "$BADGE" | sed -E "s/.*versionName='([^']+)'.*/\1/")
mkdir -p ../updates ../cloudflare/public
cp $APK ../updates/car.apk.tmp && mv ../updates/car.apk.tmp ../updates/car.apk
cp $APK ../CarLauncher.apk
printf '{"versionCode": %s, "versionName": "%s"}\n' "$CODE" "$NAME" > ../updates/version.json
# Cloudflare copy (works with this PC off): same files, deployed as a static Worker
cp ../updates/car.apk ../updates/version.json ../cloudflare/public/
printf '<!DOCTYPE html><html dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>Car Launcher</title></head><body style="font-family:sans-serif;font-size:40px;text-align:center;padding-top:80px;background:#0f1318;color:#eee"><a style="color:#4fa8ff" href="/car.apk">⬇️ Car Launcher %s</a></body></html>\n' "$NAME" > ../cloudflare/public/index.html
(cd ../cloudflare && npx --yes wrangler deploy >/dev/null 2>&1) && echo "cloudflare: deployed" || echo "cloudflare: DEPLOY FAILED"
echo "published $NAME ($CODE)"
