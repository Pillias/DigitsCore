#!/usr/bin/env bash
# Play 업로드용 AAB 만들기: 번들 안의 R8 매핑(BUNDLE-METADATA/.../proguard.map)을 빼고 업로드 키로 다시 서명합니다.
# 매핑이 번들의 약 1/3(압축 3~4MB)을 차지해, 브라우저 업로드 도구의 10MB 한도를 넘기 때문입니다.
# 앱 내용(dex·리소스·versionCode)은 그대로이고, 매핑은 따로 .txt로 꺼내 둡니다.
#   Play Console → 최신 버전 및 번들 → 해당 버전 → 다운로드 → ReTrace 매핑 파일 → 업로드
# 네이티브 라이브러리(SQLCipher 등)도 <이름>-native-debug-symbols.zip으로 꺼내 둡니다. 받은 .so가 이미 기호를 뺀 것이라
# 빌드 설정(debugSymbolLevel)으로는 기호 파일이 생기지 않아, 같은 화면 → 네이티브 디버그 기호 → 업로드로 올립니다.
#
# 사용법: scripts/play_bundle.sh <입력.aab> [출력.aab] [매핑.txt]
#   기본 출력: <입력>-play.aab, <입력>-mapping.txt (이름의 -release.aab를 바꿈)
# 키·비밀번호: 환경변수 DIGITSCORE_UPLOAD_* → ~/.keystore/digitscore-upload.properties → local.properties (빌드와 같은 순서)
set -euo pipefail

IN="${1:?사용법: scripts/play_bundle.sh <입력.aab> [출력.aab] [매핑.txt]}"
BASE="${IN%.aab}"; BASE="${BASE%-release}"
OUT="${2:-${BASE}-play.aab}"
MAP="${3:-${BASE}-mapping.txt}"
SYM="${BASE}-native-debug-symbols.zip"
ENTRY="BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map"

prop() {
  local key="$1" v=""
  for f in "$HOME/.keystore/digitscore-upload.properties" local.properties; do
    [[ -f "$f" ]] || continue
    v="$(grep "^digitscore.upload.$key=" "$f" | head -n 1 | cut -d= -f2- || true)"
    if [[ -n "$v" ]]; then printf '%s' "$v"; return 0; fi
  done
  return 0
}
STORE="${DIGITSCORE_UPLOAD_STORE_FILE:-$(prop storeFile)}"; STORE="${STORE:-$HOME/.keystore/digitscore-upload.jks}"
STOREPASS="${DIGITSCORE_UPLOAD_STORE_PASSWORD:-$(prop storePassword)}"
ALIAS="${DIGITSCORE_UPLOAD_KEY_ALIAS:-$(prop keyAlias)}"
KEYPASS="${DIGITSCORE_UPLOAD_KEY_PASSWORD:-$(prop keyPassword)}"
[[ -f "$STORE" && -n "$STOREPASS" && -n "$ALIAS" && -n "$KEYPASS" ]] || { echo "업로드 키 설정을 찾지 못했습니다" >&2; exit 1; }

# 매핑 꺼내기와 서명 없는 복사본 만들기 (기존 서명 파일은 버림)
python3 - "$IN" "$OUT" "$MAP" "$ENTRY" "$SYM" <<'EOF'
import sys, zipfile
src, dst, mapping, entry, sym = sys.argv[1:]
def is_sig(n):
    return n == 'META-INF/MANIFEST.MF' or (n.startswith('META-INF/') and n.rsplit('.', 1)[-1] in ('SF', 'RSA', 'EC', 'DSA'))
found = False
with zipfile.ZipFile(src) as zi, zipfile.ZipFile(dst, 'w') as zo:
    for info in zi.infolist():
        if info.filename == entry:
            found = True
            with open(mapping, 'wb') as f:
                f.write(zi.read(info))
            continue
        if is_sig(info.filename):
            continue
        zo.writestr(info, zi.read(info))
if not found:
    print('번들에 매핑이 없습니다(이미 빠졌거나 R8을 쓰지 않음). 다시 서명만 합니다.')
# base/lib/<ABI>/<이름>.so → <ABI>/<이름>.so (Play 네이티브 디버그 기호 zip 형식)
with zipfile.ZipFile(src) as zi:
    libs = [n for n in zi.namelist() if n.startswith('base/lib/') and n.endswith('.so')]
    if libs:
        with zipfile.ZipFile(sym, 'w', zipfile.ZIP_DEFLATED) as zs:
            for n in libs:
                zs.writestr(n[len('base/lib/'):], zi.read(n))
EOF

jarsigner -keystore "$STORE" -storepass "$STOREPASS" -keypass "$KEYPASS" \
  -sigalg SHA256withRSA -digestalg SHA-256 "$OUT" "$ALIAS" >/dev/null
jarsigner -verify "$OUT" | grep -q "jar verified" || { echo "서명 확인 실패: $OUT" >&2; exit 1; }
keytool -printcert -jarfile "$OUT" 2>/dev/null | grep -E "SHA1:" || true
ls -l "$IN" "$OUT"
[[ -f "$MAP" ]] && ls -l "$MAP"
[[ -f "$SYM" ]] && ls -l "$SYM"
SIZE=$(stat -f %z "$OUT" 2>/dev/null || stat -c %s "$OUT")
(( SIZE < 10000000 )) || echo "주의: Play용 AAB가 10MB를 넘습니다 ($SIZE bytes). 브라우저 업로드 도구로는 올릴 수 없습니다."
echo "PLAY_BUNDLE_DONE $OUT"
