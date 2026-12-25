# Execution History — `{STAGE}`

## 1. 메타 정보
- **실행 일시 (KST):** `YYYY-MM-DD HH:MM:SS +09:00`
- **수행 단계 (`stage`):** `{Wave 0 / Wave 1 / Gate 1 / Wave 2 / Gate 2 / Wave 3 / Gate 3 / Compare}`
- **투입 Agent:** `{01_analyzer_labeler ... 06_reviewer_verifier}`
- **실행 유형 (자동 추론):** `{NEW | RERUN | PARTIAL | FIX}`
- **결과 상태:** `{DONE | PASS | FAIL | BLOCKED}`
- **이전 참조 이력 (자동 조회):** `{none 또는 이전 history 파일명}`

## 2. 작업 개요
- **수행 목적:**
- **대상 범위:** _(기본 `ALL`, 부분 지정 시 해당 패키지/클래스)_
- **이전 실행 대비 변경점:** _(신규 실행 시 `-`)_
- **항목 Diff 요약 (재수행 `RERUN`/`PARTIAL` 시):**
  - `신규(Added)`: _(예: 0건)_
  - `변경(Modified)`: _(예: 0건)_
  - `유지(Unchanged)`: _(예: 0건)_
  - `미존재 후보(Missing)`: _(예: 0건 — 즉시 삭제 금지, `확인 필요` 표기)_

## 3. 입력 정보 (Input Snapshot)
> ⚠️ **보안 주의:** `.env` 비밀번호, 토큰, 실제 운영 DB 접속 문자열은 절대 기록하지 않습니다.

- **사용 프롬프트 요약:**
- **대상 경로 (`INPUT_DIR`):**
- **제외 경로 (`EXCLUDE_DIR`):**
- **입력 모드 (자동 감지):** `{DML-Only | Partial | Full}`
- **Maven/DB 프로파일 (기본 `local`):** `{local | oracle9i}`
- **주요 환경/설정 스냅샷:**
  - JDK: `JDK 11`
  - Spring Boot / MyBatis: `2.7.18` / `2.3.2`
  - Target SQL 호환 기준: `Oracle 9i (9.2.x)`
  - 기타 설정(변수명만 기록):

## 4. 수행 결과 요약
- **생성/수정/삭제 파일 목록:**
  - _(예: `docs/call_tree.md` — 작성)_
- **핵심 지표:**
  - 분석/전환 대상 건수:
  - `statementType="CALLABLE"` 건수:
  - Oracle 9i 비호환 SQL 건수:
  - `[EX-*]` 라벨 건수:
  - `[DDL-INFERRED]` / `확인 필요` 건수:
  - `docs/mapper_requests.md` `OPEN` 건수:
  - 빌드/테스트 결과: _(예: `./mvnw test -Plocal` → `PASS` / 미실행 시 `N/A`)_

## 5. 이슈 및 후속 조치
- **미결 사항 / 반려 지시서:**
- **중단 리포트 *(이슈로 연쇄 중단 시 필수 — `FAIL`/`BLOCKED`)*:**
  - 실패 단계 / 중단 사유:
  - 근거 위치 (`파일:라인`) / 담당 Agent:
  - 재현 명령:
  - 재개 방법: *(조치 후 동일 `.wave` 상태에서 `/wave` 재실행)*
- **다음 권장 단계 및 프롬프트:**
