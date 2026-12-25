# Execution History — `refactor_state_dir`

## 1. 메타 정보
- **실행 일시 (KST):** `2026-12-25 21:09:53 +09:00`
- **수행 단계 (`stage`):** `refactor_state_dir` *(작업 상태 `state/` 루트 분리 및 `@LegacyNote` 문구 정리)*
- **투입 Agent:** `Coordinator`
- **실행 유형 (자동 추론):** `FIX`
- **결과 상태:** `DONE`
- **이전 참조 이력 (자동 조회):** `20261225_210354_refactor_read_cud_mapper.md`

## 2. 작업 개요
- **수행 목적:**
  1. `docs/`에 혼재되어 있던 동적 작업 상태(SSOT) 산출물(`call_tree`, `registry`, `mapper_requests`, `review_report`, `index.html`) 및 `assets/`를 루트 `state/`(`state/assets/`)로 분리하고 `docs/plan/`·`docs/sample/`은 원본 그대로 유지.
  2. 이전 Read/CUD 물리 분리 후 `@LegacyNote`에 잔존하던 `OrderMstMapper.xml` 문구 2건을 `OrderMstReadMapper.xml` / `OrderMstCudMapper.xml`로 정리.
- **대상 범위:** `state/`, `docs/`(`plan/`·`sample/` 제외), `scripts/`, `.agent/`, `.wave*`, `AGENTS.md`, `GEMINI.md`, `GUIDE.md`, `README.md`, `history/assets/`, Java `@LegacyNote` 2건
- **이전 실행 대비 변경점:**
  - `docs/`는 정적 자료(`plan/`, `sample/`) 전용으로 단순화
  - `state/`는 전환 작업 상태(SSOT) 및 오프라인 대시보드 전용 (`state/assets/mermaid.min.js` 포함 자기 완결형)
  - `history/`는 `history/assets/` 유지, 네비게이션 및 Mermaid 참조 경로를 `../state/`로 전환
- **항목 Diff 요약 (재수행 `RERUN`/`PARTIAL` 시):**
  - `신규(Added)`: `state/` 디렉터리 생성 (기존 이동 파일 10개 + `assets/` 3개)
  - `변경(Modified)`: 스크립트 3개, `@LegacyNote` 2건, 규칙·문서·`.wave*` 30개 (`docs/plan/`·`docs/sample/` 무변경)
  - `유지(Unchanged)`: `docs/plan/`, `docs/sample/`, 기존 `history/*.md` 이력 원본
  - `미존재 후보(Missing)`: 없음

## 3. 입력 정보 (Input Snapshot)
> ⚠️ **보안 주의:** `.env` 비밀번호, 토큰, 실제 운영 DB 접속 문자열은 절대 기록하지 않습니다.

- **사용 프롬프트 요약:** `@LegacyNote` 어노테이션 권장안 정리 + 분리 방안 2안(루트 `state/` 이동, `assets/`는 `state/assets/`로 이동, `docs/plan/` 유지)
- **대상 경로 (`INPUT_DIR`):** `docs/` → `state/`
- **제외 경로 (`EXCLUDE_DIR`):** `docs/plan/`, `docs/sample/`
- **입력 모드 (자동 감지):** `DML-Only`
- **Maven/DB 프로파일 (기본 `local`):** `local`
- **주요 환경/설정 스냅샷:**
  - JDK: `JDK 11` (`temurin-11.jdk`)
  - Spring Boot / MyBatis: `2.7.18` / `2.3.2`
  - Target SQL 호환 기준: `Oracle 9i (9.2.x)`
  - 기타 설정(변수명만 기록): 해당 없음

## 4. 수행 결과 요약
- **생성/수정/삭제 파일 목록:**
  - **이동 (`docs/` → `state/`):** `assets/`(`common.css`, `common.js`, `mermaid.min.js`), `call_tree.{md,html}`, `registry.{md,html}`, `mapper_requests.{md,html}`, `review_report.{md,html}`, `index.html`
  - **수정 — Java `@LegacyNote` (2개):**
    - `src/main/java/dev/wonsama/service/lv2/common/CustGradeNameFunction.java:16` (`OrderMstMapper.xml` → `OrderMstReadMapper.xml`)
    - `src/main/java/dev/wonsama/service/lv4/order/CancelOrderOrchestrator.java:65` (`OrderMstMapper.xml` → `OrderMstCudMapper.xml`)
  - **수정 — 스크립트 (3개):** `scripts/render_docs_html.py`, `scripts/render_history_html.py`, `.agent/skills/wave/scripts/validate_wave.py`
  - **수정 — 규칙/문서/설정 (31개):** `AGENTS.md`, `GEMINI.md`, `GUIDE.md`, `README.md`, `.wave`, `.wave.{0,1,2,3,gate1,gate2,gate3}.example`, `.agent/skills/wave/SKILL.md`, `.agent/rules/exception_labels.md`, `.agent/agents/01~06*.md`, `.agent/workflows/wave0~3*.md`, `state/{call_tree,registry,mapper_requests,review_report}.md`, `{state,history}/assets/common.{css,js}`
  - **무변경:** `docs/plan/`, `docs/sample/`
- **핵심 지표:**
  - 분석/전환 대상 건수: 이동 파일 `10`개(폴더 `assets/` 포함) / 경로 치환 스크립트·문서 `34`개 / `@LegacyNote` 정리 `2`건
  - `statementType="CALLABLE"` 건수: `0`
  - Oracle 9i 비호환 SQL 건수: `0`
  - `[EX-*]` 라벨 건수: 기존 유지
  - `[DDL-INFERRED]` / `확인 필요` 건수: 기존 유지
  - `state/mapper_requests.md` `OPEN` 건수: `0`
  - 빌드/테스트 결과: `./mvnw test -Plocal` → `51 run, 0 failed, 0 errors, 2 skipped` (`BUILD SUCCESS`, `1.614s`) / HTML `--check` `state` 5개·`history` 9개 `[PASS]` / 잔존 `docs/` 상태 경로 참조 `0건`

## 5. 이슈 및 후속 조치
- **미결 사항 / 반려 지시서:**
  - 차단 결함 없음. `docs/plan/`은 수정 금지 원칙에 따라 원본 표기를 유지하며, 과거 `history/*.md` 이력 역시 보존함 (파생 HTML 내비게이션/Mermaid 경로는 `../state/`로 재렌더링 완료).
  - `state/review_report.md:54`의 `SettleMstMapper.xml:74` 언급은 Gate 3 당시 검증 스냅샷 기록이므로 그대로 보존.
- **다음 권장 단계 및 프롬프트:**
  - 추후 신규 패키지 분석 또는 재전환 시 `state/`만 백업·초기화하고 `/wave`를 실행.
