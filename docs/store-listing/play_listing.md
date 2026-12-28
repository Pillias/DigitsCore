# Google Play 스토어 등록정보

기준 빌드: v1.1.6 (2026-12-25 게시), 앱 이름·짧은 설명·자세한 설명 첫 문장은 2026-12-26 게시, 코어 지수 설명 줄은 2026-12-28 제출(검토 중). Play Console → 사용자 늘리기 → 스토어 등록정보에 언어별로 붙여 넣습니다.
제한: 앱 이름 30자, 짧은 설명 80자, 자세한 설명 4,000자. 짧은 설명에 엔 대시(–)를 쓰면 Play가 가이드라인 경고를 냅니다.
기능이나 권한이 바뀌면 이 파일을 같은 변경에서 고칩니다. 문구의 기준은 [제품 원칙](../PRODUCT_PRINCIPLES.md)입니다(점수 하나로 어제·최근의 나와 비교해 나아지고 싶게, 막지 않음).
앱 이름을 바꾸면 다시 심사를 받고, 진행 중인 검토가 있으면 처음부터 다시 시작합니다. 검토가 없을 때 바꿉니다.

## 휴대전화 스크린샷 (언어별 4장)

`java scripts/store/CaptionScreenshots.java`가 `store_assets/screenshots/raw/{ko,en}/01~04.png` 원본에 문구를 얹어 `store_assets/screenshots/{ko,en}/`에 만듭니다. 문구는 스크립트 안에 있습니다.
원본은 실제 기기의 release 빌드로 며칠 쓴 뒤 찍습니다(앱 이름이 "DigitsCore Dev"로 보이거나 기록이 0min이면 안 됨). 다른 사람의 앱 이름·알림이 보이지 않게 하고, 원본 폴더는 git에 넣지 않습니다.

v1.1.6 스크린샷(2026-12-25)은 에뮬레이터에서 찍었습니다.
1. `StoreDemoSeed`(androidTest, `seedStoreDemo=true`일 때만 에뮬레이터에서 돎)로 14일 치 시험 기록을 넣습니다. `connectedDebugAndroidTest`는 끝나고 앱을 지우므로 `am instrument`로 실행합니다.
2. 실제로 YouTube·Chrome을 쓰고 잠금 해제를 몇 번 합니다. 에뮬레이터는 잠금 화면이 꺼져 있으면 잠금 해제가 기록되지 않으니 `adb shell locksettings set-disabled false`로 켜고 찍은 뒤 되돌립니다.
3. `app/src/debug/res/values*/strings.xml`의 이름을 잠시 "DigitsCore"로 바꾼 빌드로 찍고 되돌립니다.
4. 상태 표시줄은 SystemUI 데모 모드(9:30, 배터리 가득)를 씁니다.
5. 네트워크를 끄고 찍습니다. 다른 사용자 평균에는 참여하지 않습니다(서버로 보낸 것 없음).

| 순서 | 화면 | ko 문구 | en 문구 |
|---|---|---|---|
| 1 | 홈 첫 화면 (지수·나와 비교·그래프) | 폰 사용을 점수 하나로 / 강제 잠금 없이, 사용과 휴식의 균형을 1~99점으로 | Your phone use in one score / No forced locks. Use and rest as one 1–99 index |
| 2 | 위로 민 홈 (목표·연속 기록) | 목표는 세 가지면 충분해요 / 한도에 닿아도 막지 않고, 연속 기록으로 이어 가요 | Three simple daily goals / No blocking at the limit, just a streak to keep |
| 3 | 통계 | 언제 많이 썼는지 한눈에 / 시간별·일별·요일별 지수와 사용 흐름 | See when you used it most / Hourly, daily and weekday views |
| 4 | 공유 카드 | 오늘의 지수를 나눠 보세요 / 지수와 연속 기록을 카드 한 장으로 | Share today's index / Your index and streak on one card |

아이콘은 `scripts/art/power_icon.py`, 대표 이미지(언어별)는 `scripts/art/feature_graphic.py`로 만듭니다.
Play의 'AI 애셋 선언'에서는 아이콘과 대표 이미지에만 AI 라벨을 붙이고, 실제 앱 화면인 스크린샷에는 붙이지 않습니다(2026-12-25 결정).

---

## ko-KR

### 앱 이름

DigitsCore: 차단 없는 스크린타임 점수

(이전: DigitsCore: 스크린타임·핸드폰 사용시간. 앱을 막지 않는다는 점을 이름에서 바로 알 수 있게 2026-12-26 바꿈. 빠진 검색어 "핸드폰 사용시간"은 자세한 설명 첫 문장에 넣음.)

(그 전: DigitsCore - 코어 지수 디지털 웰빙. "코어 지수"는 검색하는 사람이 없어 사람들이 찾는 말로 바꿉니다. 2026-11-19 검색어 조사: "스크린타임"이 검색량이 가장 많고, Play 자동완성에서 "핸드폰 사용"·"폰 사용" 다음 1순위가 "사용시간"입니다. "디지털 디톡스"는 검색량이 적어 짧은 설명으로 옮깁니다. 2026-11-19 v0.9.47 검토에 함께 제출, 2026-11-23 게시됨.)

### 짧은 설명

강제로 막는 기능은 없습니다. 폰 사용과 쉰 시간을 1~99점 하나로, 어제의 나와 비교하세요.

(이전: 스마트폰 사용과 휴식의 균형을 1~99점 코어 지수 하나로. 강제 잠금 없는 디지털 디톡스.)

(그 전: …앱을 잠그지 않는 디지털 디톡스. "잠그지 않는다"만 쓰면 아무 기능이 없는 것처럼 읽혀 1.0.0에서 "강제 잠금 없는"으로 바꿉니다. 스크린샷 1번 문구도 같은 이유로 바꿨습니다.)

### 자세한 설명

핸드폰 사용시간을 자세히 보여주는 앱은 많습니다. 그런데 너무 자세한 내용은 오히려 지금 내 상태를 아는 데 방해가 된다고 생각했습니다. 그래서 지금 사용과 휴식의 균형을 1~99점 코어 지수 하나로 보여 줍니다. 앱을 강제로 잠그지 않습니다. 대신 점수로 지금의 나를 어제·지난주의 나와 비교하게 해서, 조금 더 나아지고 싶은 마음이 들게 합니다.

이름에는 두 가지 뜻이 있습니다. 디지털 디톡스(Digital detox)의 점수(Score)를 보여 준다는 뜻과, 이것이 숫자(Digits)의 핵심(Core)이라는 뜻입니다.

■ 코어 지수
• 어제 점수에서 이어지는 하나의 점수입니다. 자정이나 24시간마다 다시 시작하지 않습니다.
• 관리할 앱을 오래 이어 쓰면 내려가고, 화면을 끄고 쉬면 다시 올라갑니다.
• 점수가 움직인 이유와 쉬면 언제 회복되는지 알려 줍니다.

■ 정확한 측정
• 화면에 실제로 보이는 앱만 셉니다. 화면을 끈 채 듣는 음악은 세지 않습니다.
• 짧은 사용과 습관성 확인까지 기록합니다.

■ 앱 등급
• 지도·통화 같은 필수 앱은 점수를 낮추지 않고, 숏폼·SNS·게임처럼 관리할 앱은 더 크게 반영합니다.
• 모두 같은 기준의 기본 등급으로 계산하고, 등급이 맞지 않으면 변경을 요청할 수 있습니다.

■ 오늘의 목표
• 목표 지수, 관리할 앱 시간, 잠금 해제 횟수 세 가지를 앱이 매일 알아서 정합니다.
• 한도에 닿아도 앱을 막지 않습니다. 조금 더 쓸지, 오늘은 그만할지 직접 고릅니다.

■ 어제의 나와 비교
• 지금 지수가 평소보다 몇 점 높은지 낮은지 바로 보여 줍니다.
• 매주 지난주와 비교한 리포트를 받고, 관리 앱을 가장 적게 쓴 날 같은 내 기록을 갱신해 갑니다.

■ 연속 기록
• 목표를 지킨 날이 이어지면 연속 기록 단계가 오릅니다.
• 보호권이 있으면 놓친 하루에도 기록이 이어집니다.

■ 화면 신호등
• 관리 앱을 오래 쓰면 화면 가장자리에 빨간불이 잠깐 켜지고, 계속 쓰면 세 번째까지 조금씩 넓어집니다. 소리나 진동 없이 쉴 때를 알려 줍니다.

■ 통계
• 시간별·일별·요일별 지수와 사용 흐름, 앱별 추세를 볼 수 있습니다.
• 매주 지난주를 정리한 리포트를 받습니다.

■ 알림 정리
• 앱마다 알림이 하루 몇 번 오는지 보고, 너무 많이 오거나 거의 열어 보지 않는 알림을 찾아 줍니다.
• 그 앱의 알림 설정을 바로 열어 드립니다. 끌지는 직접 정합니다.

■ 위젯과 상태바
• 앱을 열지 않아도 상태바와 홈 화면 위젯으로 지금 지수를 확인합니다.
• 밝은·어두운 테마, 한국어·영어를 지원합니다.

■ 개인정보 보호
• 계정을 만들지 않습니다. 사용 기록은 기기 밖으로 나가지 않고 암호화해 저장합니다.
• '다른 사용자 평균'은 기본 꺼짐입니다. 켠 사람만 하루 1회 전날 요약을 보내고, 앱 이름과 앱별 시간은 보내지 않습니다.
• 비밀번호를 건 백업 파일로 새 폰에 옮길 수 있습니다.

■ 필요한 권한
• 사용 정보 접근(필수): 어떤 앱을 얼마나 썼는지 계산합니다.
• 알림(선택): 상태바에 지수를 표시합니다.
• 다른 앱 위에 표시(선택): 화면 신호등에만 씁니다.
• 알림 접근(선택): 조용한 알림까지 세고 쌓인 알림을 치울 때만 씁니다. 앱·시각·알림 종류만 쓰고 제목과 내용은 읽지 않으며, 기기 밖으로 보내지 않습니다.

DigitsCore는 의료용 앱이 아닙니다. 코어 지수는 스마트폰 사용 습관을 돌아보기 위한 참고 지표입니다.

문의: DigitsCore@gmail.com

---

## en-US

### App name

DigitsCore: Screen Time Score

(Previously: DigitsCore Screen Time Tracker. Changed 2026-12-26 together with the Korean name.)

(Before that: DigitsCore: Core Index. 2026-11-19 search check, US: "screen time" has by far the most search volume, and Play autocomplete suggests "screen time tracker", "phone usage tracker" and "app usage tracker". Nobody searches for "score". The name is exactly 30 characters, so there is no colon. Submitted with the v0.9.47 review on 2026-11-19, live since 2026-11-23.)

### Short description

No blocking. Your phone use and breaks as one score from 1 to 99, vs. yesterday.

(Previously: One Core Index for phone usage and rest. A digital detox with no forced locks.)

(Before that: …A digital detox that never locks apps. Changed for 1.0.0 together with screenshot caption 1.)

### Full description

Many apps show detailed phone-usage numbers. But too much detail can get in the way of knowing where you stand right now. So DigitsCore shows the balance of your use and rest as one number: the Core Index (1–99). Nothing is force-locked. Instead, the score lets you compare yourself with yesterday and last week, so you want to do a little better.

The name carries two meanings: the Score of a digital detox, and the Core of your Digits.

■ Core Index
• One running score that carries over from day to day. It never restarts at midnight or after 24 hours.
• It drops during long stretches in apps you want to manage, and rises again when the screen is off.
• It tells you why it moved and when a rest will bring it back.

■ Accurate measurement
• Only the app actually on screen counts. Music with the screen off does not.
• Short use and habitual checks are recorded too.

■ App grades
• Essentials like maps and calls never lower the index, while apps you want to manage, like short video, social and games, count more.
• Everyone shares the same default grades, and you can request a change if one looks wrong.

■ Daily goals
• Three goals are set for you each day: an index floor, managed app time and unlocks.
• Reaching a limit never blocks an app. You decide whether to keep going or stop for today.

■ Compare with your past self
• See right away how many points you are above or below your usual.
• Get a weekly report compared with the week before, and beat your own records like your lowest managed-app day.

■ Streaks
• Your streak stage goes up as goal days add up.
• A shield keeps your streak alive on a missed day.

■ Screen-edge light
• After long use of a managed app, a soft red glow briefly lights the screen edge, growing a little up to the third time if you keep going. No sound, no vibration.

■ Statistics
• Hourly, daily and weekday views of your index and usage, plus per-app trends.
• A weekly report sums up the week before.

■ Notification cleanup
• See how many notifications each app sends a day, and find the ones that come too often or that you rarely open.
• Jump straight to that app's notification settings. You decide what to turn off.

■ Widgets and status bar
• See your index in the status bar and on home-screen widgets without opening the app.
• Light and dark themes, English and Korean.

■ Privacy
• No account. Your usage history never leaves the device and is stored encrypted.
• "Compare with other users" is off by default. Only if you turn it on, a summary of the previous day is sent once a day, without app names or per-app time.
• Move to a new phone with a password-protected backup file.

■ Permissions
• Usage access (required): to calculate which apps you used and for how long.
• Notifications (optional): to show your index in the status bar.
• Display over other apps (optional): only for the screen-edge light.
• Notification access (optional): only to count silent notifications and clear piled-up ones. It uses the app, time and notification type, never reads titles or contents, and sends nothing off your phone.

DigitsCore is not a medical app. The Core Index is a reference for reflecting on your phone habits.

Contact: DigitsCore@gmail.com
