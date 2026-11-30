# 다른 사용자 평균 (v1.1, 원하는 사람만 참여)

DigitsCore가 처음으로 인터넷을 쓰는 기능입니다. **기본 꺼짐**이고, 설정 > 데이터에서 켠 사람만 참여합니다. 목적은 순위가 아니라 내 수준이 어디쯤인지 알고 목표 점수를 정하는 데 참고하는 것입니다. [제품 원칙](PRODUCT_PRINCIPLES.md)의 '비교는 좋은 방향으로'를 처음 구현하는 기능입니다. 순위표와 백분위는 만들지 않습니다.

## 정해진 것 (2026-11-28)

| 항목 | 결정 |
| :--- | :--- |
| 서버 | Cloudflare Workers(수집·삭제 엔드포인트) + D1(저장) + 주 1회 Cron 집계. 평균표는 Worker가 정적 JSON으로 제공 |
| 서버 위치 | D1 위치 힌트 APAC. 한국 리전이 없으므로 개인정보처리방침에 국외 이전으로 적습니다 |
| 보관 기간 | 하루 요약 원본 365일, 지나면 자동 삭제. 평균표에는 5명 이상인 칸의 평균·표준편차만 남습니다 |
| 참여 ID | 기기에서 만든 무작위 값(UUID v4), 30일마다 교체. 계정·광고 ID·기기 ID와 연결하지 않습니다 |
| 삭제 | 참여를 끄면 보관 기간 안에 쓴 모든 참여 ID의 서버 기록 삭제를 바로 요청합니다. 네트워크가 없으면 연결될 때 다시 보냅니다 |
| 화면 노출 분류 | 요일 유형(평일·주말). 연령대·성별·생활 유형 칸은 참여자가 충분해지면 엽니다 |
| 최소 인원 | 한 칸에 서로 다른 참여자 5명 미만이면 그 칸은 평균표에 넣지 않습니다. 앱도 한 번 더 확인합니다 |

## 보내는 것

끝난 하루(기기 시간 00:00~24:00)의 요약만 보냅니다. 참여 직후 최근 5일 요약을 바로 보내 곧 비교할 수 있게 하고, 이후에는 하루가 끝날 때마다 그날 요약을 보냅니다. 오늘처럼 끝나지 않은 날은 보내지 않습니다. 설정의 '보내는 내용 보기'에서 보낼 내용을 그대로 볼 수 있습니다.

```json
{
  "schema": 1,
  "pid": "3f0c…(무작위 UUID)",
  "date": "2026-11-27",
  "tzOffsetMin": 540,
  "dayType": "weekday",
  "profile": { "ageBand": "30s", "gender": "none", "lifestyle": "worker" },
  "score": { "final": 72, "avg": 70, "min": 58, "max": 81, "hourly": [75, 76, null, "…24칸"] },
  "managedMin": 80,
  "screenMin": 250,
  "unlocks": 63,
  "unlockEffect": -2.1,
  "longestRestMin": 120,
  "goals": { "set": true, "met": 2 },
  "streakBucket": "7-13",
  "usagePeriod": "30+",
  "quality": { "coveragePct": 96, "imported": false },
  "device": { "maker": "samsung", "android": 15, "model": 6, "app": "1.1.0" }
}
```

| 필드 | 형태 | 비고 |
| :--- | :--- | :--- |
| `score.*` | 정수 1~99 | `hourly`는 시간별 마지막 값, 기록 없는 시간은 `null` |
| `managedMin`, `screenMin`, `longestRestMin` | 분, 10분 단위 반올림 | |
| `unlocks` | 정수 | 실제 잠금 해제만 |
| `unlockEffect` | 소수 한 자리 P | 잠금 해제 간격이 지수에 준 효과의 합 |
| `profile.ageBand` | `14-19`·`20s`·`30s`·`40s`·`50+`·`none` | 14세 미만은 참여할 수 없습니다 |
| `profile.gender` | `male`·`female`·`none` | 선택 |
| `profile.lifestyle` | `worker`·`student`·`other`·`none` | 선택 |
| `streakBucket` | `0`·`1-6`·`7-13`·`14-29`·`30+` | 구간만 |
| `usagePeriod` | `<7`·`7-30`·`30+` | 첫 기록 이후 일수 구간 |
| `quality.coveragePct` | 0~100 | 측정이 이어진 비율. 낮은 날은 서버가 평균에서 뺍니다 |
| `quality.imported` | 참거짓 | 지난 기록을 불러와 복원한 날 |
| `device.maker` | `samsung`·`google`·`xiaomi`·`other` | 기기 모델명은 보내지 않습니다 |

**보내지 않는 것**: 앱 이름·패키지, 앱별 시간, 시각 단위 사용 기록, 위치, 기기 모델명, 이메일·전화·계정·광고 ID, 정확한 나이.

로드맵 초안의 기상·취침 시각과 관리 앱 수 구간은 보내지 않습니다. 앱 등급이 1.0.0부터 모두 같은 기준이라 관리 앱 수로 보정할 필요가 없고, 기상·취침은 지금 앱이 따로 재지 않기 때문입니다.

## 받는 것: `benchmark_v1.json`

서버가 하루 두 번(00:00·12:00 UTC, 한국 09:00·21:00) 최근 28일 자료로 만들고, 앱은 참여 직후와 이후 12시간마다 받아 기기에 둡니다(수 KB, 바뀌지 않았으면 304). 비교는 기기 안의 내 기록과 이 표를 견주므로, 표에 5명 이상 칸이 있으면 참여하자마자 보입니다.

```json
{
  "schema": 1,
  "generatedAt": "2026-12-07",
  "windowDays": 28,
  "modelVersion": 6,
  "minParticipants": 5,
  "cells": [
    {
      "dayType": "all", "participants": 42,
      "final": { "mean": 70.4, "sd": 9.2 },
      "avg": { "mean": 69.8, "sd": 8.7 },
      "managedMin": { "mean": 96, "sd": 70 },
      "screenMin": { "mean": 260, "sd": 110 },
      "unlocks": { "mean": 71, "sd": 30 },
      "longestRestMin": { "mean": 110, "sd": 60 },
      "hourly": [{ "mean": 74.1, "sd": 6.0 }, null, "…24칸"]
    },
    { "dayType": "weekday", "participants": 40, "…": "…" },
    { "dayType": "weekend", "lifestyle": "student", "participants": 6, "…": "…" }
  ]
}
```

- 칸은 `dayType`(`all`·`weekday`·`weekend`)과 선택 분류(`lifestyle`·`ageBand`·`gender`)로 구분합니다. 앱은 같은 요일 유형 칸을 먼저 찾고, 없으면 `all`을 씁니다.
- `participants`가 5 미만인 칸이나 `modelVersion`이 다른 표는 쓰지 않습니다.
- 서버는 `quality.coveragePct < 80`, `quality.imported = true`, `usagePeriod = "<7"`인 날을 평균에서 뺍니다.

## 화면

| 위치 | 표시 |
| :--- | :--- |
| 히어로 카드 | '평소보다 +3P' 아래 '다른 사용자 +5P' (같은 요일 유형, 같은 시간대 평균과 비교) |
| 통계 24시간 그래프 | 회색 점선 하나: 다른 사용자 하루 평균 |
| 관리 앱·잠금 해제 상세 | 숫자 옆 '평균 1h 50min' 한 줄과 '평균보다 많음/비슷/적음'(±0.5 표준편차) |

표준점수는 숫자로 보여 주지 않고 많음·비슷·적음 판정에만 씁니다.

## 통신 규칙

- 주소: 빌드 설정 `digitscore.benchmarkBaseUrl`(Gradle 속성, `gradle.properties`에 운영 주소) 또는 환경변수 `DIGITSCORE_BENCHMARK_BASE_URL`(우선). 비어 있으면 설정에 참여 항목이 나타나지 않고 앱은 인터넷을 쓰지 않습니다.
- `POST {base}/v1/daily` 본문은 위 JSON. 같은 `pid`·`date`는 서버가 덮어씁니다.
- `POST {base}/v1/delete` 본문 `{"pids": ["…"]}`. 그 ID들의 모든 기록을 지웁니다.
- `GET {base}/v1/benchmark_v1.json` (`If-None-Match` 지원). 첫 집계 전에는 404이고 앱은 다음 주기에 다시 받습니다.
- HTTPS만 씁니다. 쿠키·계정 헤더는 보내지 않습니다. 서버는 IP 주소를 저장하지 않습니다(IP 컬럼 없음, Workers 로그·추적·Logpush 꺼짐).
- 서버 코드·배포 절차: `server/benchmark-worker/` (Cloudflare Workers + D1, 위치 힌트 APAC).
- 작업은 JobScheduler로 6시간마다 네트워크가 있을 때 돕니다. 보낼 요약이 없으면 아무것도 하지 않습니다. 실패하면 다음 주기에 다시 시도하고, 5일이 지난 요약은 버립니다. 서버가 형식·날짜 범위로 거절(4xx, 408·429 제외)한 요약은 다시 보내지 않고 건너뜁니다.
