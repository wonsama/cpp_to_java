# Execution History — `refactor_read_cud_mapper`

## 1. 메타 정보
- **실행 일시 (KST):** `2026-12-25 21:03:54 +09:00`
- **수행 단계 (`stage`):** `refactor_read_cud_mapper` *(전환 완료 후 Mapper Read/CUD 물리 분리)*
- **투입 Agent:** `Coordinator`, `02_core_mapper_lv1`
- **실행 유형 (자동 추론):** `FIX`
- **결과 상태:** `DONE`
- **이전 참조 이력 (자동 조회):** `20261225_205040_gate3_review.md`

## 2. 작업 개요
- **수행 목적:** 기존 단일 `~Mapper.{java,xml}` 7쌍을 조회 전용 `~ReadMapper.{java,xml}` 7쌍과 변경 전용 `~CudMapper.{java,xml}` 7쌍(총 14쌍)으로 물리 분리하고, `1Lv` 서비스 14개·`docs/registry.md`·전역 규칙/에이전트/워크플로/가이드 문서를 일괄 갱신하여 추후 Wave 재수행 시에도 2종 분리 규칙이 강제되도록 반영함.
- **대상 범위:** `src/main/java/dev/wonsama/mapper/`, `src/main/resources/mapper/`, `src/main/java/dev/wonsama/service/lv1/`, `docs/registry.md`, 전역 규칙·가이드 문서
- **이전 실행 대비 변경점:**
  - 단일 `~Mapper` 금지 및 `~ReadMapper` / `~CudMapper` 물리 분리 의무화
  - `SELECT ... FOR UPDATE` 2건 및 `SEQUENCE.NEXTVAL` 4건은 `<select>` 태그 기준으로 `~ReadMapper`에 배치하되, 추후 R/W DataSource 물리 분리를 대비해 XML 주석 및 Java `@LegacyNote`에 `[RW-PRIMARY]` 마킹 추가
  - `dto/` (19개), `service/lv2/` (10개), `service/lv3/` (8개), `service/lv4/` (3개), `src/test/` (14개) 코드는 수정 0건
- **항목 Diff 요약 (재수행 `RERUN`/`PARTIAL` 시):**
  - `신규(Added)`: `~ReadMapper`/`~CudMapper` 28개 파일 (Java 14 + XML 14)
  - `변경(Modified)`: `1Lv` 서비스 14개, `docs/registry.md`, 규칙·가이드 문서 10개
  - `유지(Unchanged)`: SQL 문장 총 27개 (`<select>` 14, `<insert>`/`<update>` 13), `#{}` 98개, `dto/`·`service/lv2..lv4/`·`src/test/`
  - `미존재 후보(Missing)`: 삭제된 단일 `~Mapper` 14개 파일 (Java 7 + XML 7)

## 3. 입력 정보 (Input Snapshot)
> ⚠️ **보안 주의:** `.env` 비밀번호, 토큰, 실제 운영 DB 접속 문자열은 절대 기록하지 않습니다.

- **사용 프롬프트 요약:** `src/main/resources` 하위 `~Mapper.xml` 목록을 `~ReadMapper` / `~CudMapper`로 물리 분리하고, 추후 Wave 재수행 시에도 단일 Mapper가 아닌 2가지 타입으로 처리되도록 규칙 반영 (권장안 진행)
- **대상 경로 (`INPUT_DIR`):** `src/main/java/dev/wonsama/mapper/`, `src/main/resources/mapper/`, `src/main/java/dev/wonsama/service/lv1/`
- **제외 경로 (`EXCLUDE_DIR`):** `docs/sample/archived/`
- **입력 모드 (자동 감지):** `DML-Only`
- **Maven/DB 프로파일 (기본 `local`):** `local`
- **주요 환경/설정 스냅샷:**
  - JDK: `JDK 11` (`temurin-11.jdk`)
  - Spring Boot / MyBatis: `2.7.18` / `2.3.2`
  - Target SQL 호환 기준: `Oracle 9i (9.2.x)`
  - 기타 설정(변수명만 기록): `RUN_DB_SMOKE_TEST`, `RUN_DB_DIFF_TEST`

## 4. 수행 결과 요약
- **생성/수정/삭제 파일 목록:**
  - **신규 생성 (28개):** `common/{AuditLog,Cust}`, `inventory/{InvHist,Item}`, `order/{OrderDtl,OrderMst}`, `settlement/SettleMst` 도메인별 `*ReadMapper.{java,xml}` 7쌍 및 `*CudMapper.{java,xml}` 7쌍
  - **삭제 (14개):** 기존 단일 `*Mapper.{java,xml}` 7쌍 (`AuditLog`, `Cust`, `InvHist`, `Item`, `OrderDtl`, `OrderMst`, `SettleMst`)
  - **수정 — 코드/레지스트리 (15개):** `src/main/java/dev/wonsama/service/lv1/` 14개 (`~Select` → `*ReadMapper`, `~Update` → `*CudMapper`), `docs/registry.md` (§1, §1.1, §2 `RG-001`~`RG-027`, §3)
  - **수정 — 규칙/문서 (10개):** `AGENTS.md`, `GEMINI.md`, `.agent/rules/naming_conventions.md`, `.agent/agents/02_core_mapper_lv1.md`, `.agent/agents/06_reviewer_verifier.md`, `.agent/workflows/wave1_lv1_lv2.md`, `.wave.1.example`, `.wave.gate1.example`, `GUIDE.md`, `README.md`
  - **무변경:** `dto/`, `service/lv2/`~`service/lv4/`, `src/test/`, `docs/sample/archived/`
- **핵심 지표:**
  - 분석/전환 대상 건수: Mapper Java `14` / XML `14` / SQL `27` (`Read 14`, `CUD 13`) / 단일 `~Mapper` 잔존 `0` / 태그 혼입 `0`
  - `statementType="CALLABLE"` 건수: `0`
  - Oracle 9i 비호환 SQL 건수: `0` (`${}` `0건`, `jdbcType=` 누락 `0건` — `98/98` 명시)
  - `[EX-*]` 라벨 건수: 기존 유지 (`[RW-PRIMARY]` 신규 `6`건: XML 6 + Java 6)
  - `[DDL-INFERRED]` / `확인 필요` 건수: 기존 유지
  - `docs/mapper_requests.md` `OPEN` 건수: `0`
  - 빌드/테스트 결과: `./mvnw test -Plocal` → `51 run, 0 failed, 0 errors, 2 skipped` (`BUILD SUCCESS`, `1.604s`) / `RUN_DB_SMOKE_TEST=true RUN_DB_DIFF_TEST=true ./mvnw test -Plocal -Dtest=OracleSmokeTest,OracleJavaDiffTest` → `11/11 PASS` (`BUILD SUCCESS`, `2.691s`)

## 5. 이슈 및 후속 조치
- **미결 사항 / 반려 지시서:**
  - 차단 결함 없음.
  - 경미한 주석/`@LegacyNote` 문구 잔존 (기능 무관):
    - `CustGradeNameFunction.java:16` (`OrderMstMapper.xml` 문구 언급)
    - `CancelOrderOrchestrator.java:65` (`OrderMstMapper.xml` 문구 언급)
    - `docs/review_report.md:54` (Gate 3 당시 이력 스냅샷의 `SettleMstMapper.xml:74` 언급 — 과거 검증 기록 보존)
  - 원격지 Oracle 9i (`ojdbc6 11.2.0.4`) 실접속 PoC 및 `3Lv` 도메인 계층표 최종 확정은 기존과 동일하게 후속 과제로 유지.
- **다음 권장 단계 및 프롬프트:**
  - 추후 Wave 1 / Gate 1 재수행 시 `.wave.1.example` / `.wave.gate1.example`의 `~ReadMapper` / `~CudMapper` 분리 검증 항목이 자동 적용됨.
  - 필요 시 R/W DataSource 분리 도입 시점에 `[RW-PRIMARY]` 표기된 6개 조회 메서드를 Primary(RW) 커넥션으로 라우팅.
