# DigitsCore 평균 서버 (v1.1 다른 사용자 평균)

원하는 사람만 참여하는 '다른 사용자 평균'의 서버입니다. Cloudflare Worker 하나와 D1 데이터베이스 하나, Cron 두 개로 돕니다. 주고받는 형식은 앱이 정하며 `docs/BENCHMARK.md`(v1.1 브랜치)와 같습니다.

| 경로 | 하는 일 |
| :--- | :--- |
| `POST /v1/daily` | 하루 요약(schema 1)을 검사해 `pid`+`date` 기준으로 저장하거나 덮어씁니다 |
| `POST /v1/delete` | `{"pids": [...]}`의 모든 기록을 지웁니다. 없는 ID도 성공(200)입니다 |
| `GET /v1/benchmark_v1.json` | 평균표(하루 두 번 갱신). `ETag`과 `If-None-Match`(304)를 지원합니다. 첫 집계 전에는 404 |
| Cron `0 0,12 * * *` | 매일 00:00·12:00 UTC(09:00·21:00 KST)에 최근 28일 평균표를 만듭니다 |
| Cron `30 1 * * *` | 매일 01:30 UTC에 365일이 지난 하루 요약을 지웁니다 |

## 저장하는 것과 하지 않는 것

- `daily` 표 한 줄 = 참여 ID 하나의 하루. 컬럼은 [migrations/0001_init.sql](migrations/0001_init.sql)에 있는 것이 전부입니다.
- 앱이 보낸 값 중 정해진 필드만 옮겨 담습니다. 모르는 필드는 버리고 저장하지 않습니다. 분 단위 값은 서버에서도 10분 단위로 반올림합니다. `tzOffsetMin`은 검사만 하고 저장하지 않습니다.
- **IP 주소를 저장하지 않습니다.** IP·User-Agent·수신 시각 컬럼이 없고, 코드는 `CF-Connecting-IP`·`X-Forwarded-For`·`request.cf`를 읽지 않으며 로그를 남기지 않습니다(`console.log` 없음). 시험에서 IP 헤더를 붙여 보내도 저장 내용에 남지 않는지 확인합니다.
- 평균표에는 서로 다른 참여 ID 5개 이상인 칸의 평균·표준편차만 들어갑니다. 시간별 칸도 그 시간을 보고한 참여 ID가 5개 미만이면 `null`입니다.

### 로그와 관측 설정 (IP가 남지 않게)

Cloudflare는 새 Worker에 관측(Workers Logs)을 기본으로 켭니다. 호출 로그에는 요청 정보가 담기므로 [wrangler.jsonc](wrangler.jsonc)에서 모두 끕니다.

```jsonc
"observability": {
  "enabled": false,
  "redact_query_string": true,
  "logs": { "enabled": false, "invocation_logs": false, "persist": false, "destinations": [] },
  "traces": { "enabled": false, "persist": false },
  "issues": { "enabled": false }
},
"logpush": false
```

배포 뒤 대시보드에서 한 번 확인합니다.

1. Workers & Pages → `digitscore-benchmark` → Settings → Observability: Workers Logs, Traces 모두 꺼짐(Disabled).
2. 같은 화면의 Logpush: 꺼짐. 계정 Analytics & Logs → Logpush에 이 Worker를 대상으로 한 작업이 없음.
3. 운영 중에는 `wrangler tail`을 쓰지 않습니다. 저장되지는 않지만 실시간으로 요청 헤더를 보여 줍니다.

Cloudflare 네트워크는 요청을 전달하려고 접속 IP를 처리합니다. 이 서비스는 그 IP를 읽거나 저장하지 않으며, Cloudflare의 처리는 개인정보처리방침의 국외 이전·위탁 항목에 적습니다. 대시보드의 Workers 지표(요청 수·오류율)는 집계값만 보여 줍니다.

### 요청 제한

IP 없이 두 가지 Rate Limiting 바인딩을 씁니다. 카운터는 Cloudflare 위치별 메모리에만 있고 우리가 저장하지 않습니다.

| 바인딩 | 키 | 한도 |
| :--- | :--- | :--- |
| `GLOBAL_LIMITER` | 경로(`daily`·`delete`·`table`) | 위치마다 분당 1,200회. 본문을 읽기 전에 검사 |
| `PID_LIMITER` | `daily:<pid>`, `delete:<가장 작은 pid>` | 분당 6회. 앱은 6시간에 한 번 보냅니다 |

그 밖의 제한: 본문 4KB(`413`), `Content-Type: application/json`만(`415`), 삭제 ID 64개까지, 날짜는 서버 UTC 날짜 기준 6일 전~1일 뒤, `dayType`이 날짜의 요일과 맞아야 합니다. 오류 응답은 필드 이름만 알려 주고 받은 값은 되돌려 보내지 않습니다.

## 집계 규칙

- 기간: 실행일(UTC) 전날까지 28일, 기기 날짜 기준.
- 빼는 날: `quality.coveragePct < 80`, `quality.imported = true`, `usagePeriod = "<7"`, 점수 모델(`device.model`)이 6이 아닌 날.
- 칸: `dayType`(`all`·`weekday`·`weekend`) × {분류 없음, `lifestyle`, `ageBand`, `gender`} 중 하나. 분류끼리 겹쳐 나누지 않고 `none`은 칸을 만들지 않습니다. 모두 열리면 최대 33칸, 약 60KB입니다(256KB를 넘으면 분류 칸을 빼고 냅니다).
- 값: `final`·`avg`·`managedMin`·`screenMin`·`unlocks`·`longestRestMin`과 24시간 `hourly`의 평균·표본 표준편차. 하루 하나가 표본 하나입니다. 점수는 소수 한 자리, 분·횟수는 정수.
- `participants`는 칸 안의 서로 다른 참여 ID 수입니다.

알아 둘 한계:

- 참여 ID가 30일마다 바뀌므로 28일 기간 안에서 한 사람이 참여 ID 두 개로 셀 수 있습니다. 5명 기준은 '참여 ID 5개'입니다.
- 계정이 없어 누군가 꾸민 요약을 많이 보내는 것을 완전히 막을 수 없습니다. 참여 ID별·경로별 제한으로 속도만 늦춥니다. 이상한 분포가 보이면 Cloudflare WAF 규칙을 더할 수 있습니다(그때도 IP를 저장하지는 않음).

## 개발

```bash
cd server/benchmark-worker
npm ci
npm test          # vitest + Workers 런타임(로컬 D1)
npm run typecheck
```

시험은 `@cloudflare/vitest-plugin`으로 실제 Workers 런타임과 로컬 D1에서 돕니다. 검사(`test/validate.test.ts`), 집계와 5명 기준(`test/aggregate.test.ts`), 엔드포인트·ETag·요청 제한·IP 미저장(`test/http.test.ts`)을 다룹니다.

로컬 실행과 Cron 시험:

```bash
npx wrangler d1 migrations apply digitscore-benchmark --local
npx wrangler dev --test-scheduled
curl "http://localhost:8787/__scheduled?cron=0+0+*+*+MON"
curl -i http://localhost:8787/v1/benchmark_v1.json
```

## 다시 오는지 보기 (1.1.6부터)

`appUse`(앱을 연 횟수·분, 위젯이 있는지, 위젯 탭 수)는 평균표에 쓰지 않고, 참여자가 매일 다시 오는지 보는 데만 씁니다. 1.1.5 이하가 보낸 행은 이 칸이 비어 있습니다(NULL). 5명 미만이면 숫자를 개인 단위로 읽지 말고 흐름만 봅니다.

```sql
-- 날짜별: 요약을 보낸 참여자, 앱을 연 사람, 위젯만 둔 사람(앱은 안 엶)
SELECT date, COUNT(*) AS sent,
       SUM(app_opens > 0) AS opened,
       SUM(app_opens = 0 AND widget = 1) AS widget_only
FROM daily WHERE app_opens IS NOT NULL GROUP BY date ORDER BY date;

-- 점수가 나쁜 날(마지막 지수 60 미만) 다음 날에도 앱을 열었는지
SELECT COUNT(*) AS bad_days, SUM(n.app_opens > 0) AS opened_next_day
FROM daily d JOIN daily n ON n.pid = d.pid AND n.date = date(d.date, '+1 day')
WHERE d.final < 60 AND n.app_opens IS NOT NULL;
```

실행은 `npx wrangler d1 execute digitscore-benchmark --remote --command "<SQL>"`. 참여 ID가 30일마다 바뀌므로 30일보다 긴 흐름은 이어 볼 수 없습니다.

## 배포 (사용자가 직접 실행)

이 저장소에서는 계정·리소스를 만들거나 배포하지 않았습니다. 아래를 순서대로 실행합니다. Wrangler 사용 통계를 보내지 않으려면 먼저 `npx wrangler telemetry disable`을 실행합니다.

1. 로그인

```bash
cd server/benchmark-worker && npm ci && npx wrangler login
```

2. D1을 APAC 위치 힌트로 만들기(완료, 2026-11-30). 새로 만들 때는 출력된 `database_id`를 [wrangler.jsonc](wrangler.jsonc)의 `DB` 항목에 넣고, wrangler가 자동으로 더한 두 번째 항목은 지웁니다.

```bash
npx wrangler d1 create digitscore-benchmark --location=apac
```

3. 표 만들기

```bash
npx wrangler d1 migrations apply digitscore-benchmark --remote
```

4. 배포 (Worker, Cron 두 개, Rate Limiting 바인딩, 관측 꺼짐이 함께 올라갑니다)

```bash
npx wrangler deploy
```

5. 확인. 첫 집계(00:00 또는 12:00 UTC) 전에는 404가 정상입니다.

```bash
curl -i https://digitscore-benchmark.<계정 하위 도메인>.workers.dev/v1/benchmark_v1.json
```

6. 위 '로그와 관측 설정'의 대시보드 확인 1~3을 합니다.

7. 앱 빌드에 주소를 넣습니다. Gradle 속성 `digitscore.benchmarkBaseUrl` 또는 환경변수 `DIGITSCORE_BENCHMARK_BASE_URL`에 `https://…workers.dev`(또는 연결한 도메인)를 넣습니다. 끝의 `/`와 `/v1`은 붙이지 않습니다.

평균표는 참여 ID 5개 이상인 칸이 생긴 뒤 다음 집계(12시간 안)부터 나옵니다. 그 전에는 칸이 빈 표(`"cells": []`)가 나가고 앱은 비교를 보여 주지 않습니다.

나중에 표 구조를 바꿀 때는 `migrations/0003_….sql`처럼 다음 번호 파일을 더하고 3번(표), 4번(배포) 순서로 다시 실행합니다. 배포를 먼저 하면 없는 칸에 쓰려다 하루 요약 저장이 실패합니다. 실행 전에 `npx wrangler whoami`로 이 데이터베이스가 있는 계정인지 확인합니다. 다른 계정이면 3번은 `could not be found [code: 7404]`로 실패하고, 4번은 그 계정에 새 Worker를 만들려고 합니다.

배포 기록: 2026-11-30 첫 배포, 2026-12-25 `0002_app_use.sql` 적용 후 배포(`appUse` 저장).
