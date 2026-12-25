---
name: wave
description: >-
  루트 `.wave` 파일 설정과 `docs/example/GUIDE.md` 프롬프트 규격에 따라 전환 Wave 또는 품질 Gate를 실행합니다.
  `.wave` 형식 검증(미치환 `{...}` 변수 및 필수 필드 누락 차단), `history/INDEX.md` 기준 동일 단계 재수행 경고 및 사용자 확인,
  작업 완료 후 `history/` 아카이브(`.md`/`.html`), `state/*.html` 동기화, 다음 단계 `.wave` 자동 갱신,
  10초 중단 유예 후 `gate3_review`까지의 순차 자동 연쇄 실행(최초 1회 재수행 확인, 이슈 시 즉시 중단 및 리포트)을 수행합니다.
  사용자가 `/wave` 또는 `.wave` 기반 단계 실행을 요청할 때 사용하세요.
---

# Wave Execution Skill (`wave`)

루트 `.wave` 파일의 설정을 검증한 뒤 `docs/example/GUIDE.md` 규격에 맞춰 해당 Wave / Gate 단계를 실행하고 `history/`에 결과를 아카이브하는 스킬입니다.

## 실행 절차 (반드시 순서대로 준수)

### Step 1. `.wave` 규격 검증 (결정론적 스크립트 실행)

먼저 아래 검증 스크립트를 실행합니다. (`.wave` 파일을 직접 수정하지 마세요.)

```bash
python3 .agent/skills/wave/scripts/validate_wave.py
```

### Step 2. 종료 코드별 분기 처리

- **Exit Code `1` (`FAIL` — `.wave` 미존재 또는 규격 불일치):**
  - **어떠한 Agent 호출·코드 수정·문서 수정·`history/` 기록도 수행하지 말고 즉시 중단**합니다.
  - `.wave` 파일이 **없는 경우** 아래 안내 문구를 출력합니다:
    > `.wave` 파일이 존재하지 않습니다. `docs/example/GUIDE.md` 파일을 참조하여 `.wave` 파일을 작성한 뒤 작업을 수행해 주세요. *(참고: `cp .wave.example .wave`)*
  - `.wave` 파일이 있으나 **규격이 일치하지 않는 경우**, 스크립트가 보고한 구체적인 불일치/누락/미치환 `{...}` 변수 목록과 함께 아래 안내 문구를 그대로 출력합니다:
    > `.wave` 파일이 `docs/example/GUIDE.md`의 Wave 프롬프트 규격과 일치하지 않습니다. `docs/example/GUIDE.md` 파일을 참조하여 `.wave` 파일을 다시 작성해 주세요.

- **Exit Code `2` (`WARN_RERUN` — 동일 단계 이전 실행 이력 존재):**
  - **자동 연쇄의 최초 시작 단계인 경우:** 즉시 실행하지 말고 중단한 뒤, 스크립트가 출력한 이전 실행 이력, 자동 추론 컨텍스트(`Run Type`, `Mode`, `Profile`, `Prev`), 그리고(Wave 0인 경우) `§8` `SHA-256` 스냅샷 Diff와 함께 경고 문구를 출력합니다.
    - 명시적으로 `Run Type: NEW`가 적혀 있는 경우 덮어쓰기 위험을 강하게 경고합니다.
    - 그 외(`RERUN` / `PARTIAL` / `FIX`)에는 **기존 ID·상태·`registry.md`(§2/§3) 보존 병합 및 전체 그래프 재계산 규칙**이 적용됨을 안내하며, **이 확인은 `gate3_review`까지 이어지는 전체 연쇄 실행에 대해 최초 1회 확인으로 간주**함을 함께 안내합니다.
    - **사용자에게 명시적 확인**을 받은 뒤에만 Step 3으로 진행합니다. (확인 전에는 Agent 호출·파일 수정·`history/` 기록 금지)
  - **이미 최초 1회 확인(또는 `NEW` 정상 승인)을 마친 자동 연쇄의 후속 단계인 경우:** 추가 `WARN_RERUN` 대기 없이 바로 Step 3으로 진행합니다. *(단, 후속 `.wave`에 명시적 `Run Type: NEW`가 지정되어 있거나 `validate_wave.py` `exit=1`이면 즉시 중단)*

- **Exit Code `0` (`PASS`):**
  - 스크립트가 자동 추론한 `Run Type`, `Mode`, `Profile`, `Prev History`를 기준으로 바로 Step 3으로 진행합니다.

### Step 3. 자동 판별 · 선행 게이트 · 안전 규칙 확인

1. **자동 추론 원칙 (사용자 입력 최소화):** `.wave`에는 `Input Dir`, `Exclude Dir`만 지정하며 `Mode` (`DML-Only`/`Partial`/`Full`), `Profile` (기본 `local`, `SPRING_PROFILES_ACTIVE=oracle9i`로 전환 가능), `Target Scope` (기본 `ALL` + §8 `SHA-256` 변경 감지), `Run Type`, `Prev History`는 `validate_wave.py`의 자동 추론 결과를 사용합니다. *(구버전 `.wave`에 명시된 경우 하위 호환으로 존중)*
2. **선행 Gate 확인 (`state/review_report.md`):**
   - `Wave 2` 실행 시: **Gate 1 `PASS`** 확인
   - `Wave 3` 실행 시: **Gate 2 `PASS`** 확인
   - 선행 Gate가 `PASS`가 아니면 실행하지 않고 사용자에게 먼저 해당 Gate 통과가 필요함을 안내합니다.
3. **제외 경로 준수:** `.wave`에 명시된 `Exclude Dir`(예: `docs/sample/archived/`)는 **절대 열람·참조하지 않습니다**.
4. **보안 준수:** `.env` 비밀번호·토큰·실제 운영 DB 접속 문자열은 출력하거나 `history/`에 기록하지 않습니다.

### Step 4. 단계별 Agent 실행

`AGENTS.md`, 해당 워크플로(`.agent/workflows/wave*.md`), 그리고 아래 매핑에 따라 Subagent를 정의/호출합니다.

| `.wave` 헤더 | `stage` 키 | 워크플로 | 담당 Agent 프롬프트 |
| :--- | :--- | :--- | :--- |
| `[Wave 0 실행]` | `wave0_analyze` | `.agent/workflows/wave0_analyze.md` | `01_analyzer_labeler` |
| `[Wave 1 실행]` | `wave1_lv1_lv2` | `.agent/workflows/wave1_lv1_lv2.md` | `02_core_mapper_lv1`, `03_leaf_logic_lv2` |
| `[Gate 1 검증]` | `gate1_review` | `.agent/workflows/wave1_lv1_lv2.md` | `06_reviewer_verifier` |
| `[Wave 2 실행]` | `wave2_lv3` | `.agent/workflows/wave2_lv3.md` | `04_facade_lv3` (+ 요청 시 `02_core_mapper_lv1`) |
| `[Gate 2 검증]` | `gate2_review` | `.agent/workflows/wave2_lv3.md` | `06_reviewer_verifier` |
| `[Wave 3 실행]` | `wave3_lv4` | `.agent/workflows/wave3_lv4.md` | `05_orchestrator_lv4` (+ 요청 시 `02_core_mapper_lv1`) |
| `[Gate 3 최종 검증]` | `gate3_review` | `.agent/workflows/wave3_lv4.md` | `06_reviewer_verifier` |

- `DML-Only` 모드(DDL/`.pks`/C++ 미제공)에서는 확정 불가 항목을 추측하지 말고 `확인 필요` 또는 `@LegacyNote("[DDL-INFERRED] ...")`로 기록합니다.
- `01_analyzer_labeler`와 `06_reviewer_verifier`는 `src/main/` 프로덕션 코드를 수정하지 않습니다.

### Step 5. 실행 이력 및 HTML 리포트 아카이브 (`history/`)

작업 완료 후 반드시 아래를 수행합니다:
1. `state/{call_tree,registry,mapper_requests,review_report}.md`가 생성·갱신·초기화된 경우 **`python3 scripts/render_docs_html.py`** 실행으로 `state/*.html` 및 `state/index.html` 동기화
2. [history/_template.md](../../../history/_template.md) 형식으로 `history/YYYYMMDD_HHMMSS_<stage>.md` *(KST 기준)* 생성
   - `.wave` 입력 스냅샷(시크릿 제외), 변경 파일 목록, 핵심 지표, Diff 요약, 다음 단계 포함
3. [history/INDEX.md](../../../history/INDEX.md)에 한 줄 요약 행 추가 (`.md` 및 `.html` 링크 동시 기재)
   - `stage` 컬럼에는 반드시 위 표의 `stage` 키(예: `wave0_analyze`, `gate1_review`)를 기록해 다음 중복 실행 감지 시 정확히 매칭되도록 합니다.
4. **`python3 scripts/render_history_html.py`** 실행으로 `history/*.html` 및 `history/index.html` 자동 생성 *(수동 HTML 작성 금지 — 토큰 절약 및 SSOT 일치)*
5. **`.wave` 다음 단계 자동 갱신:** 작업이 정상 완료(`DONE`/`PASS`)되면 아래 순서표에 따라 루트 `.wave` 파일을 다음 단계 템플릿(`docs/example/wave.*.example` 기준, `Input Dir`/`Exclude Dir`는 직전 값 승계)으로 갱신합니다.
   - `wave0_analyze` (`DONE`) → `docs/example/wave.1.example` (`[Wave 1 실행]`)
   - `wave1_lv1_lv2` (`DONE`) → `docs/example/wave.gate1.example` (`[Gate 1 검증]`)
   - `gate1_review` (`PASS`) → `docs/example/wave.2.example` (`[Wave 2 실행]`)
   - `wave2_lv3` (`DONE`) → `docs/example/wave.gate2.example` (`[Gate 2 검증]`)
   - `gate2_review` (`PASS`) → `docs/example/wave.3.example` (`[Wave 3 실행]`)
   - `wave3_lv4` (`DONE`) → `docs/example/wave.gate3.example` (`[Gate 3 최종 검증]`)
   - `gate3_review` (`PASS`) → 전체 전환 완료 안내 (`.wave` 유지, 연쇄 종료)

### Step 6. 자동 연쇄 실행 (10초 중단 유예) 및 이슈 중단

1. **이슈 발생 시 즉시 중단 (`Hard Stop`) 및 리포트:**
   - 다음 조건 중 하나라도 발생하면 **무한 재수정/재시도를 금지**하고 즉시 연쇄를 중단합니다:
     - `validate_wave.py` `exit=1` (규격 오류/파일 누락)
     - Gate 결과 `FAIL` 또는 `BLOCKED` (`CALLABLE > 0`, Oracle 9i 비호환 SQL, 단일 `~Mapper` 잔존, Read/CUD 태그 혼입, 계층/순환 위반, `state/mapper_requests.md` `OPEN > 0` 등)
     - `./mvnw test-compile`·`./mvnw test` 실패 또는 실DB Diff 불일치
     - Subagent 오류/타임아웃 또는 필수 산출물 미생성
     - `render_docs_html.py --check` / `render_history_html.py --check` 실패
   - **중단 리포트 작성:** `history/YYYYMMDD_HHMMSS_<stage>.md`(+ `.html`)에 상태 `FAIL`/`BLOCKED`로 기록하고(Gate는 `state/review_report.md` 갱신 + `render_docs_html.py` 동기화), **실패 단계 · 중단 사유 · 파일:라인 근거 · 담당 Agent · 재현 명령 · 재개 방법**을 명시합니다.
   - **`.wave` 유지:** 다음 단계로 넘기지 않고 실패한 현재 단계를 그대로 유지합니다.
   - *참고:* `DML-Only`의 `확인 필요` / `[DDL-INFERRED]` 및 Gate의 비차단 `INFO`는 중단 사유가 아니며 기록 후 연쇄를 계속합니다.

2. **정상 완료 시 10초 중단 유예 후 다음 단계 자동 진행:**
   - 시작 단계가 `wave0`~`wave3`, `gate1`~`gate2` 중 어디든, `DONE`/`PASS`이고 사용자가 `"이번 단계만 실행"` 등 단일 실행을 명시하지 않았다면 `gate3_review`까지 자동 연쇄합니다.
   - 사용자에게 완료 요약과 함께 아래 안내 문구를 출력한 뒤 **`schedule(DurationSeconds=10, TimerCondition="any")`** 를 등록하고 턴을 종료합니다 *(기본 10초, 사용자 요청 시 시간 변경 가능)*:
     > `작업이 완료되었습니다 ({STAGE}: {RESULT}). 10초 후 다음 단계({NEXT_STAGE})를 자동 수행합니다. 중단하려면 N(또는 아무 메시지)을 입력하십시오.`
   - **10초 내 사용자 입력 수신:** 타이머가 자동 취소되므로 연쇄를 중단하고 사용자 요청을 처리합니다. (갱신된 `.wave`는 그대로 남아 추후 `/wave`로 이어서 재개 가능)
   - **10초 무응답 타이머 만료:** 깨어나는 즉시 Step 1부터 다음 단계(`.wave`)를 실행하되, **최초 1회 `WARN_RERUN` 확인은 이미 승인된 상태로 간주**하여 끝까지 연쇄합니다. *(단, `gate3_review` 완료 시 타이머 없이 최종 완료 안내 후 종료)*
   - **`schedule` 미지원 환경 Fallback (예: Codex 등):** 비동기 타이머 도구가 없는 환경에서는 자동 대기 대신 다음 단계 진행 여부(`Y/N`)를 사용자에게 확인받은 뒤 진행합니다.
