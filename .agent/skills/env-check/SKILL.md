---
name: env-check
description: >-
  현재 환경이 Oracle PL/SQL → Java(MyBatis) 6-Agent 전환 작업을 수행할 수 있는지 읽기 전용으로 진단합니다.
  JDK 11, ./mvnw, Python 3, AGENTS.md/state/history 필수 파일, .phase 규격(validate_phase.py 재사용),
  HTML 대시보드 동기화, Docker Oracle(local) 또는 ojdbc6(oracle9i), .env 키 존재 여부(시크릿 값 비노출),
  입력 소스 및 Codex/Antigravity 공용 스킬 상태를 점검합니다.
  사용자가 `/env-check` 또는 작업 환경 사전 점검을 요청할 때 사용하세요.
---

# Environment Preflight Skill (`env-check`)

전환 작업(Wave 0~3 / Gate 1~3)을 수행하기 전에 로컬/원격지 실행 환경을 **읽기 전용(Read-Only)**으로 진단하는 스킬입니다.

## 안전 원칙 (필수)

- **읽기 전용:** 파일 수정, 패키지 설치, Docker 컨테이너 기동, `.env` 생성 등을 자동으로 수행하지 않습니다. 진단 결과와 **해결 명령**만 안내합니다.
- **시크릿 보호:** `.env` 내 비밀번호·토큰·접속 문자열 값은 **절대 출력하거나 기록하지 않습니다** (`SET`/`MISSING` 여부만 확인).

## 실행 절차

### Step 1. 환경 진단 스크립트 실행

사용자 요청에 맞는 모드·프로파일로 실행합니다.

```bash
# 기본 진단 (Wave 0~2 및 오프라인 단위 테스트 가능 여부)
python3 .agent/skills/env-check/scripts/check_env.py

# 전체 진단 (Gate 3 / 실DB Diff 전 Docker·.env·DB 건강성까지 엄격 검사)
python3 .agent/skills/env-check/scripts/check_env.py --mode full

# 실DB 접속 스모크 테스트 포함 (명시 요청 시에만 실행)
python3 .agent/skills/env-check/scripts/check_env.py --mode full --smoke

# 원격지 Oracle 9i 프로파일 점검
python3 .agent/skills/env-check/scripts/check_env.py --profile oracle9i

# 기계 판독용 JSON 출력
python3 .agent/skills/env-check/scripts/check_env.py --json
```

### Step 2. 종료 코드별 해석 및 보고

| Exit Code | 상태 | 의미 |
| :---: | :---: | :--- |
| `0` | `PASS` | 모든 필수·권장 점검 통과 — 바로 `/phase` 실행 가능 |
| `2` | `WARN` | 제한적 작업 가능 (`WARN_RERUN`, HTML 미동기화, `base` 모드의 Docker 미기동 등) |
| `1` | `FAIL` | 차단 요건 미충족 (`JDK 11` 없음, `.phase` 오류, `Input Dir` 없음, `full` 모드 DB 미준비 등) |

### Step 3. 사용자 보고 형식

스크립트 결과를 바탕으로 간결하게 정리합니다:
1. **종합 판정** (`PASS` / `WARN` / `FAIL`) 및 현재 `mode` / `profile`
2. **`FAIL`·`WARN` 항목 목록**과 각 항목의 **복붙 가능한 해결 명령**
3. **작업 가능 범위 안내** (예: "`base` 통과 → Wave 0~2 가능, Docker 기동 후 Gate 3 가능")
4. 사용자가 조치를 원한다고 명시할 때만 별도로 수정/실행합니다.
