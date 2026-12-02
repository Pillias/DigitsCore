#!/bin/bash
# DigitsCore v1.1.0: 테스트 → 서명된 AAB/APK 빌드 → 버전 커밋 (build), GitHub 릴리스 (publish)
# 1.0.3 → 1.1.0은 MINOR가 바뀌므로, 릴리스 빌드의 자동 +1을 감안해 PATCH=-1·VERSION_CODE=1099로 두고 빌드합니다.
set -euo pipefail
cd "$(dirname "$0")/../../.."
source scripts/dev/env.sh
STEP="${1:-build}"
BRANCH="release/v1.1.0"

if [ "$STEP" = "build" ]; then
  echo "== 1. 작업 트리 확인"; git status --short
  test "$(git branch --show-current)" = "$BRANCH"
  echo "== 2. 단위 테스트"; ./gradlew :app:testDebugUnitTest --no-daemon -q
  echo "== 3. 디자인 점검"; STRICT=1 bash scripts/design_check.sh
  echo "== 4. 버전 준비 (릴리스 빌드가 PATCH·VERSION_CODE를 1 올려 1.1.0 / 1100이 됨)"
  grep -q '^VERSION_CODE=1003$' version.properties || grep -q '^VERSION_CODE=1099$' version.properties \
    || { echo "VERSION_CODE가 1003(또는 1099)이 아닙니다. version.properties 확인"; exit 1; }
  perl -pi -e 's/^MINOR=.*/MINOR=1/; s/^PATCH=.*/PATCH=-1/; s/^VERSION_CODE=.*/VERSION_CODE=1099/; s/^DEBUG_BUILD=.*/DEBUG_BUILD=0/' version.properties
  echo "== 5. 릴리스 빌드"; ./gradlew :app:bundleRelease :app:assembleRelease --no-daemon -q
  V="$(grep '^MAJOR=' version.properties | cut -d= -f2).$(grep '^MINOR=' version.properties | cut -d= -f2).$(grep '^PATCH=' version.properties | cut -d= -f2)"
  CODE="$(grep '^VERSION_CODE=' version.properties | cut -d= -f2)"
  echo "버전: $V (code $CODE)"
  test "$V" = "1.1.0" && test "$CODE" = "1100" || { echo "버전이 1.1.0/1100이 아닙니다: $V/$CODE"; exit 1; }
  APK=$(ls app/build/outputs/apk/release/*.apk | head -1)
  OUT="${OUT_DIR:-../../..}"
  cp app/build/outputs/bundle/release/app-release.aab "$OUT/DigitsCore-v${V}-release.aab"
  cp "$APK" "$OUT/DigitsCore-v${V}-release.apk"
  echo "== 6. 서명 확인 (업로드 키 SHA1 A6:CD:47:42:...:6C:8A 여야 함)"
  keytool -printcert -jarfile "$OUT/DigitsCore-v${V}-release.aab" 2>&1 | grep -E "SHA1|Owner|소유자" || true
  BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
  "$BT/apksigner" verify --print-certs "$OUT/DigitsCore-v${V}-release.apk" | grep -E "SHA-1|Signer #1 certificate DN"
  "$BT/aapt2" dump badging "$OUT/DigitsCore-v${V}-release.apk" | grep -E "^package:|uses-permission: name='android.permission.INTERNET'"
  ls -la "$OUT/DigitsCore-v${V}-release.aab" "$OUT/DigitsCore-v${V}-release.apk"
  echo "== 6b. Play 업로드용 AAB (매핑을 빼고 다시 서명, 매핑은 따로 .txt)"
  bash scripts/play_bundle.sh "$OUT/DigitsCore-v${V}-release.aab"
  echo "== 7. 버전 커밋"
  git add version.properties
  git commit -m "release: v${V} (versionCode ${CODE}) - new home, opt-in average comparison${TR:-}"
  echo "BUILD_DONE v${V}"
fi

if [ "$STEP" = "publish" ]; then
  V="1.1.0"; OUT="${OUT_DIR:-../../..}"
  git push origin "$BRANCH"
  # GitHub 노트에는 Play Console용 블록을 빼고 한국어·영어 부분만 담습니다.
  NOTES="$(mktemp)"; awk '/^## Play Console/{exit} {print}' "docs/release-notes/v${V}.md" | perl -0pe 's/\s*---\s*\z/\n/' > "$NOTES"
  gh release create "v${V}" "$OUT/DigitsCore-v${V}-release.apk" "$OUT/DigitsCore-v${V}-release.aab" \
    --target "$BRANCH" --title "DigitsCore v${V}" --notes-file "$NOTES"
  gh release view "v${V}" --json url,assets --jq '.url, (.assets[].name)'
  echo "PUBLISH_DONE"
fi
