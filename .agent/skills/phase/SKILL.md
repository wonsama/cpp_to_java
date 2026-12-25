---
name: phase
description: >-
  루트 `.phase` 파일 설정과 `docs/example/GUIDE.md` 프롬프트 규격에 따라 전환 Phase 또는 품질 Gate를 실행합니다.
  `.phase` 형식 검증(미치환 `{...}` 변수 및 필수 필드 누락 차단), `history/INDEX.md` 기준 동일 단계 재수행 경고 및 최초 1회 확인,
  도메인 슬라이스(Owner/Domain/Allow Write) 기반 Phase 2 병렬 수행, `history/` 아카이브(`.md`/`.html`), `state/*.html` 동기화,
  다음 단계 `.phase` 자동 갱신 및 10초 중단 유예 후 `gate3_review`까지의 순차 자동 연쇄 실행(이슈 시 즉시 중단 및 리포트)을 수행합니다.
  사용자가 `/phase` 또는 `.phase` 기반 단계 실행을 요청할 때 사용하세요.
---

# Phase Execution Skill (`phase`)

루트 `.phase` 파일의 설정을 검증한 뒤 `docs/example/GUIDE.md` 규격에 맞춰 해당 Phase / Gate 단계를 실행하고 `history/`에 결과를 아카이브하는 스킬입니다. *(구 `wave` 스킬 통합 — `Wave 0~3` ↔ `Phase 0~3`)*

## 실행 절차 (반드시 순서대로 준수)

### Step 1. `.phase` 규격 검증 (결정론적 스크립트 실행)

먼저 아래 검증 스크립트를 실행합니다. (`.phase` 파일을 직접 수정하지 마세요.)

```bash
python3 .agent/skills/phase/scripts/validate_phase.py
```

### Step 2. 종료 코드별 분기 처리

- **Exit Code `1` (`FAIL` — `.phase` 미존재 또는 규격 불일치):**
  - **어떠한 Agent 호출·코드 수정·문서 수정·`history/` 기록도 수행하지 말고 즉시 중단**합니다.
  - `.phase` 파일이 **없는 경우** 아래 안내 문구를 출력합니다:
    > `.phase` 파일이 존재하지 않습니다. `docs/example/GUIDE.md` 파일을 참조하여 `.phase` 파일을 작성한 뒤 작업을 수행해 주세요. *(참고: `cp .phase.example .phase`)*
  - `.phase` 파일이 있으나 **규격이 일치하지 않는 경우**, 스크립트 오류 목록과 함께 아래 안내 문구를 출력합니다:
    > `.phase` 파일이 `docs/example/GUIDE.md`의 Phase 프롬프트 규격과 일치하지 않습니다. `docs/example/GUIDE.md` 파일을 참조하여 `.phase` 파일을 다시 작성해 주세요.

- **Exit Code `2` (`WARN_RERUN` — 동일 단계 이전 실행 이력 존재):**
  - **자동 연쇄의 최초 시작 단계인 경우:** 즉시 실행하지 말고 이전 이력, 자동 추론 컨텍스트(`Run Type`, `Mode`, `Profile`, `Prev`), 슬라이스 범위, (Phase 0인 경우) `§8` `SHA-256` 스냅샷 Diff와 함께 경고 문구를 출력하고 **최초 1회 확인**을 받습니다.
    - 명시적 `Run Type: NEW`는 덮어쓰기 위험을 강하게 경고합니다.
    - 그 외(`RERUN`/`PARTIAL`/`FIX`)는 기존 ID·상태·`state/registry.md`(§2/§3) 보존 병합 규칙을 안내합니다.
  - **이미 최초 1회 확인을 마친 자동 연쇄 후속 단계:** 추가 대기 없이 Step 3으로 진행합니다.

- **Exit Code `0` (`PASS`):**
  - 스크립트가 자동 추론한 컨텍스트(`Run Type`, `Mode`, `Profile`, `Owner`, `Domain`)로 바로 Step 3으로 진행합니다.

### Step 3. 자동 판별 · 슬라이스 경계 · 안전 규칙 확인

1. **자동 추론 원칙:** `.phase` 기본 필드는 `Input Dir`, `Exclude Dir` 2개이며 `Mode`/`Profile`/`Run Type`/`Prev History`는 `validate_phase.py`가 자동 추론합니다.
2. **멀티 작업자 슬라이스 경계 (Phase 2):** `.phase`에 `Owner`, `Domain`, `Allow Write`, `Read-Only`가 지정되어 있으면 **허용 범위 외 코드 수정 및 `Shared` 임의 구현을 금지**합니다. 누락 쿼리는 `state/requests/REQ-<domain>-<seq>.md`로 위임합니다.
3. **선행 Gate 확인 (`state/review_report.md`):**
   - `Phase 2` 실행 시: **Gate 1 `PASS`** (또는 Phase 1 Shared 완료) 확인
   - `Phase 3` 실행 시: **Gate 2 `PASS`** 확인
4. **제외 경로·시크릿 준수:** `Exclude Dir`(예: `docs/sample/archived/`) 열람 금지, `.env` 시크릿 값 출력/기록 금지.

### Step 4. 단계별 Agent 실행

`AGENTS.md`, 해당 워크플로(`.agent/workflows/phase*.md`), 그리고 아래 매핑에 따라 Subagent를 호출합니다. *(병렬 Subagent 미지원 환경에서는 단일 세션이 역할 프롬프트를 순차 전환하되 쓰기 경계를 엄수합니다.)*

| `.phase` 헤더 | `stage` 키 | 구 `wave` 키 (호환) | 워크플로 | 담당 Agent |
| :--- | :--- | :--- | :--- | :--- |
| `[Phase 0 실행]` | `phase0_analyze` | `wave0_analyze` | `.agent/workflows/phase0_analyze.md` | `01_analyzer_labeler` |
| `[Phase 1 실행]` | `phase1_shared` | `wave1_lv1_lv2` | `.agent/workflows/phase1_shared.md` | `02_core_mapper_lv1`, `03_leaf_logic_lv2` |
| `[Gate 1 검증]` | `gate1_review` | - | `.agent/workflows/phase1_shared.md` | `06_reviewer_verifier` |
| `[Phase 2 실행]` | `phase2_slice` | `wave2_lv3` | `.agent/workflows/phase2_slice.md` | `04_facade_lv3` (+ 요청 시 `02_core_mapper_lv1`) |
| `[Gate 2 검증]` | `gate2_review` | - | `.agent/workflows/phase2_slice.md` | `06_reviewer_verifier` |
| `[Phase 3 실행]` | `phase3_integrate` | `wave3_lv4` | `.agent/workflows/phase3_integrate.md` | `05_orchestrator_lv4` (+ 요청 시 `02_core_mapper_lv1`) |
| `[Gate 3 최종 검증]` | `gate3_review` | - | `.agent/workflows/phase3_integrate.md` | `06_reviewer_verifier` |

- `DML-Only` 모드에서는 확정 불가 항목을 추측하지 말고 `확인 필요` / `@LegacyNote("[DDL-INFERRED] ...")`로 기록합니다.
- `01_analyzer_labeler`와 `06_reviewer_verifier`는 `src/main/` 프로덕션 코드를 수정하지 않습니다.

### Step 5. 실행 이력 · HTML 동기화 · `.phase` 자동 갱신

1. `state/*.md` 변경 시 `python3 scripts/render_docs_html.py` 실행 (`state/*.html`, `state/index.html` 동기화)
2. `history/YYYYMMDD_HHMMSS_<stage>[_<owner>].md` 로그 작성
3. `history/INDEX.md` 갱신 (`stage` 컬럼에 위 표의 `stage` 키 기록)
4. `python3 scripts/render_history_html.py` 실행 (`history/*.html`, `history/index.html` 동기화)
   - *멀티 작업자 브랜치(`Owner` 지정) 작업 시에는 `state/*.html`, `history/*.html`, `history/INDEX.md` 커밋을 생략하고 개별 `.md`만 커밋합니다 (`main` 병합/CI 시 재생성).*
5. **`.phase` 다음 단계 자동 갱신 (`DONE`/`PASS` 시):**
   - `phase0_analyze` → `docs/example/phase.1.example` (`[Phase 1 실행]`)
   - `phase1_shared` → `docs/example/phase.gate1.example` (`[Gate 1 검증]`)
   - `gate1_review` → `docs/example/phase.2.example` (`[Phase 2 실행]`) *(또는 `scripts/plan_phase2_slices.py`로 담당자별 `state/slices/<domain>.phase` 분배)*
   - `phase2_slice` → `docs/example/phase.gate2.example` (`[Gate 2 검증]`)
   - `gate2_review` → `docs/example/phase.3.example` (`[Phase 3 실행]`)
   - `phase3_integrate` → `docs/example/phase.gate3.example` (`[Gate 3 최종 검증]`)
   - `gate3_review` → 전체 완료 안내 (`.phase` 유지, 연쇄 종료)

### Step 6. 자동 연쇄 실행 (10초 중단 유예) 및 이슈 중단

1. **이슈 발생 시 즉시 중단 (`Hard Stop`) 및 리포트:**
   - `validate_phase.py` `exit=1`, Gate `FAIL`/`BLOCKED`, `./mvnw test-compile`·`test`·Diff 실패, Subagent 오류/누락, HTML `--check` 실패 시 무한 재수정 없이 중단하고 실패 단계·사유·`파일:라인`·담당 Agent·재현 명령·재개 방법을 기록합니다. (`.phase`는 현재 단계 유지)
2. **정상 완료 시 10초 중단 유예 후 다음 단계 자동 진행:**
   - 안내 문구 출력 후 `schedule(DurationSeconds=10, TimerCondition="any")`로 대기합니다 *(단일 실행 명시 시 생략)*.
   - **10초 내 입력:** 타이머 자동 취소(중단). 추후 `/phase`로 재개.
   - **10초 무응답:** 다음 단계 자동 실행 *(최초 1회 `WARN_RERUN` 승인 유지)*.
   - **`schedule` 미지원 환경 Fallback (예: Codex 등):** 자동 대기 대신 다음 단계 진행 여부(`Y/N`)를 사용자에게 확인받은 뒤 진행합니다.
