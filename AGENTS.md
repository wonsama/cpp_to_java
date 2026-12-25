# AGENTS.md — Oracle PL/SQL → Java(MyBatis) 6-Agent 전환 전역 헌법

이 저장소는 기존 C++ 소스에서 `CALLABLE` 방식으로 호출하던 Oracle Package Procedure/Function을 **MyBatis 기반 Java 4계층 Service 아키텍처**로 이관하는 작업 공간입니다. 모든 Agent와 Subagent는 아래 원칙을 예외 없이 준수합니다.

## 1. 기준 문서 (Single Source of Truth)

기존 설계 문서 (수정 금지):
- [A. 전환 전략 및 설계 가이드.md](./docs/plan/A.%20전환%20전략%20및%20설계%20가이드.md)
- [B. Agent 분리 및 병렬 전환 운영 계획.md](./docs/plan/B.%20Agent%20분리%20및%20병렬%20전환%20운영%20계획.md)
- [B1~B6 Agent 명세](./docs/plan/)
- [C. Directory tree.txt](./docs/plan/C.%20Directory%20tree.txt)
- [D. Java(MyBatis) 6-Agent 전환 작업 절차서.md](./docs/plan/D.%20Java(MyBatis)%206-Agent%20전환%20작업%20절차서.md)
- [D1. 작업 절차.svg](./docs/plan/D1.%20작업%20절차.svg) / [D2. 계층별 호출 허용 방향.svg](./docs/plan/D2.%20계층별%20호출%20허용%20방향.svg)

작업 중 공유 상태 문서 (`state/`):
- `state/call_tree.md`: `01_analyzer_labeler` 작성 — Call Tree, Depth, 1Lv~4Lv 분류, `[EX-*]` 라벨
- `state/registry.md`: `01_analyzer_labeler` 초기화 / `02_core_mapper_lv1` 갱신 — `1Lv` 메서드·DTO 중앙 레지스트리
- `state/mapper_requests.md`: `03~05` 요청 등록 / `02_core_mapper_lv1` 구현 및 완료 처리 — 쿼리 추가 요청 큐
- `state/review_report.md`: `06_reviewer_verifier` 작성 — Gate 1~3 PASS/FAIL 및 수정 지시서

상세 공통 규칙:
- 네이밍 규칙: `.agent/rules/naming_conventions.md`
- 예외 라벨 기준: `.agent/rules/exception_labels.md`
- Phase 실행 워크플로: `.agent/workflows/phase0_analyze.md` ~ `phase3_integrate.md`

---

## 2. 절대 금지 사항 (Hard Constraints)

1. **`statementType="CALLABLE"` 금지:** MyBatis XML 및 Java 코드 어디에서도 `CALLABLE` 호출을 사용하지 않는다 (0건 목표). 불가피한 구간은 반드시 `.agent/rules/exception_labels.md`의 `[EX-*]` 라벨과 대체안을 Call Tree 및 `@LegacyNote`에 기록한다.
2. **단방향 호출(`상위 → 하위`) 엄수:** 하위가 상위를 호출하거나 순환 참조를 만드는 것을 원천 차단한다.
3. **계층별 호출 허용 매트릭스:**

| 계층 | 네이밍 규칙 | 허용 호출 대상 | 금지 사항 |
| :--- | :--- | :--- | :--- |
| **1Lv** | `~Select`, `~Update` *(또는 `~Insert`, `~Delete`)* | `~ReadMapper` (`~Select`), `~CudMapper` (`~Update`) | 타 Service 호출 금지, 복잡한 업무 분기 금지, 단일 `~Mapper` 사용 금지, Read/CUD 태그 혼입 금지 |
| **2Lv** | `~Procedure`, `~Function` *(Leaf)* | `1Lv` Service | `Mapper` 직접 호출 금지, 타 `2Lv` 이상 호출 금지 |
| **3Lv** | `~Facade` *(구 `~Process` 대체)* | `1Lv`, `2Lv`, 단방향 도메인/Depth 규칙 하의 하위 `3Lv` | `Mapper` 직접 호출 금지, `4Lv` 호출 금지, 동일 깊이 순환 호출 금지 |
| **4Lv** | `~Orchestrator` *(구 `~MixIn` 대체)* | `1Lv` ~ `3Lv` Service | `Mapper` 직접 호출 금지, `4Lv` 간 상호 호출 금지 |

4. **Mapper 직접 수정 금지 (`2Lv~4Lv`):** `03~05` Agent는 `mapper/` 및 `resources/mapper/`를 수정하지 않고 `state/mapper_requests.md`에 요청을 등록한다.
5. **Oracle `NULL` 바인딩 `jdbcType` 필수:** MyBatis 파라미터 바인딩 시 `jdbcType`을 누락하지 않는다.
6. **프로덕션 코드 직접 수정 금지 (`01`, `06`):** 분석(`01`)과 검증(`06`) Agent는 프로덕션 Java/XML 코드를 수정하지 않는다.

---

## 3. 병렬 충돌 방지 규칙

1. **중앙 레지스트리 선조회 의무:** 코드 생성 전 반드시 `state/registry.md`를 먼저 조회하여 중복 쿼리·중복 DTO 생성을 방지하고 기존 `1Lv` 메서드를 재사용한다.
2. **쿼리 추가 위임:** 누락 쿼리는 `state/mapper_requests.md`에 명세(입력, 출력, 조건, 요청자)로 남기고 `02_core_mapper_lv1`이 일괄 반영 후 `state/registry.md`를 갱신한다.
3. **쓰기 권한 경계 엄수:** 각 Agent는 아래 지정된 경로만 수정한다.

| Agent | 프롬프트 경로 | 쓰기 허용 범위 |
| :--- | :--- | :--- |
| `01_analyzer_labeler` | `.agent/agents/01_analyzer_labeler.md` | `state/call_tree.md`, `state/registry.md` (초기화) |
| `02_core_mapper_lv1` | `.agent/agents/02_core_mapper_lv1.md` | `src/main/java/**/dto/`, `src/main/java/**/mapper/`, `src/main/java/**/service/lv1/`, `src/main/resources/mapper/`, `state/registry.md`, `state/mapper_requests.md` (상태 갱신) |
| `03_leaf_logic_lv2` | `.agent/agents/03_leaf_logic_lv2.md` | `src/main/java/**/service/lv2/`, `state/mapper_requests.md` (요청 추가) |
| `04_facade_lv3` | `.agent/agents/04_facade_lv3.md` | `src/main/java/**/service/lv3/`, `state/mapper_requests.md` (요청 추가) |
| `05_orchestrator_lv4` | `.agent/agents/05_orchestrator_lv4.md` | `src/main/java/**/service/lv4/`, `state/mapper_requests.md` (요청 추가) |
| `06_reviewer_verifier` | `.agent/agents/06_reviewer_verifier.md` | `src/test/`, `state/review_report.md` |

---

## 4. 트랜잭션 및 파라미터 변환 원칙

- **`@Transactional` 경계:** 원칙적으로 `3Lv` 또는 `4Lv` 진입점에 선언하며, `1Lv`/`2Lv`는 상위 트랜잭션에 참여(`REQUIRED`)한다.
- **`AUTONOMOUS_TRANSACTION` 분리:** `[EX-TX]` 라벨링된 로직은 동일 클래스 내부 호출을 피하고 **별도 Spring Bean**의 `@Transactional(propagation = Propagation.REQUIRES_NEW)`로 분리한다.
- **`IN/OUT` 겸용 파라미터 분리:** PL/SQL의 `IN/OUT` 파라미터는 Java 입력 DTO와 Return 객체로 명확히 분리한다.
- **AS-IS 추적성:** 모든 전환 클래스/메서드에 Javadoc 및 `@LegacyRef("PKG_NAME.PROC_NAME")`로 원본 위치를 남긴다.

---

## 5. Subagent 오케스트레이션 지침

Coordinator(메인 Agent)는 각 Phase 진행 시 `.agent/agents/<agent_name>.md`의 시스템 프롬프트를 기반으로 Subagent를 정의/호출하며, **Gate(`06_reviewer_verifier`) 결과가 `PASS`일 때만 다음 Phase로 진행**한다.
- Phase 0: `01_analyzer_labeler` (단일) → `state/call_tree.md` 완료, 미확인 호출 0건
- Phase 1: `02_core_mapper_lv1` (테이블별 병렬) + `03_leaf_logic_lv2` (프로시저별 병렬) → **Gate 1**
- Phase 2: `04_facade_lv3` (도메인/Call Depth 오름차순 병렬) → **Gate 2**
- Phase 3: `05_orchestrator_lv4` (단일/소수 정예) → **Gate 3** (Oracle-Java Diff 테스트 포함)
- **Subagent 미지원 환경 Fallback (예: 일부 Codex 환경):** 병렬 Subagent 호출 도구가 없는 경우, 단일 세션이 각 단계에 해당하는 `.agent/agents/01~06*.md` 역할 프롬프트를 **순차적으로 전환**해 수행하며 §3의 Agent별 쓰기 권한 경계를 동일하게 엄수한다.

### 5.1 자동 순차 실행(Auto-Chain) · 10초 중단 유예 · 이슈 중단 원칙
- **적용 범위:** `phase0_analyze`뿐 아니라 **`phase1_shared`, `gate1_review`, `phase2_slice`, `gate2_review`, `phase3_integrate` 등 어느 단계(Gate 포함)에서 시작해도** 정상 종료(`DONE`/`PASS`) 시 `gate3_review`까지 순차 자동 실행한다. *(단, 사용자가 `"이번 단계만 실행"` 등 단일 실행을 명시하면 해당 단계만 수행하고 종료)*
- **최초 1회 재수행 확인:** 자동 연쇄 시작 단계에서 `WARN_RERUN`(`exit=2`)이 감지되면 **최초 시작 시점에 1회만** 사용자 확인을 받는다. 승인되면 후속 단계(`phase*` / `gate*`)의 동일 단계 기존 이력은 추가 확인 없이 끝까지 연쇄 수행한다. *(단, 명시적 `Run Type: NEW` 덮어쓰기 위험이 있는 경우는 여전히 차단·개별 확인)*
- **단계 간 10초 중단 유예 (`schedule`):** 각 단계가 `DONE`/`PASS`로 끝나고 `.phase`·`history/`·`state/*.html` 동기화가 완료되면, 즉시 다음 단계로 넘어가지 않고 아래 안내를 출력한 뒤 **`schedule(DurationSeconds=10, TimerCondition="any")`** 로 대기한다 *(기본 10초, 사용자 요청 시 변경 가능)*.
  - 안내 문구: `작업이 완료되었습니다 ({STAGE}: {RESULT}). 10초 후 다음 단계({NEXT_STAGE})를 자동 수행합니다. 중단하려면 N(또는 아무 메시지)을 입력하십시오.`
  - 10초 내 사용자 입력(`N` 포함 아무 메시지)이 들어오면 타이머가 자동 취소되어 중단한다. 무응답 시 10초 후 자동 재개하여 다음 단계를 실행한다. *(실시간 `10, 9, 8...` 텍스트 카운트다운은 채팅 인터페이스 제약으로 미지원)*
  - **`schedule` 미지원 환경 Fallback (예: Codex 등):** 비동기 타이머 도구가 없는 환경에서는 단계 완료 후 자동 대기 대신 다음 단계 진행 여부(`Y/N`)를 사용자에게 확인받고, 승인 시 다음 단계로 진행한다. *(이미 승인된 연쇄 실행이라도 타이머가 없으면 임의 무중단 질주를 방지하기 위해 확인 권장)*
- **이슈 발생 시 즉시 중단 (`Hard Stop`) 및 리포트:** 아래 차단 조건 중 하나라도 발생하면 **무한 재수정/재시도를 금지**하고 해당 단계에서 즉시 중단하여 리포트(`history/` `.md`/`.html`, Gate 시 `state/review_report.md` 포함)를 작성한 뒤 사용자 확인을 대기한다.
  - `validate_phase.py` `exit=1` (`.phase` 미존재 또는 규격 오류)
  - Gate 결과 `FAIL` 또는 `BLOCKED` (`CALLABLE > 0`, Oracle 9i 비호환 SQL, 단일 `~Mapper` 잔존, Read/CUD 태그 혼입, 계층/순환 위반, `state/mapper_requests.md` `OPEN > 0` 등)
  - `./mvnw test-compile`·`./mvnw test` 실패 또는 실DB Diff 불일치
  - Subagent 오류/타임아웃 또는 필수 산출물 누락
  - `render_docs_html.py --check` / `render_history_html.py --check` 실패
- **비차단(`Warn/Info`) 항목 처리:** `DML-Only` 모드의 `확인 필요` / `[DDL-INFERRED]` 에스컬레이션과 Gate의 비차단 `INFO` 권고는 `state/` 및 `history/`에 누적 기록하고 자동 연쇄를 계속 진행한다.
- **중단 리포트 필수 항목:** 실패 단계, 중단 사유(에러 요약), 파일:라인 근거, 담당 Agent, 재현 명령, 재개 방법(조치 후 `/phase` 재실행).

---

## 6. 실행 이력 아카이빙 (`history/`)

1. `docs/example/GUIDE.md` 또는 프롬프트를 통해 Phase / Gate / 비교 검증 작업을 수행할 때마다, 작업 종료 시 **`history/YYYYMMDD_HHMMSS_<stage>.md`** *(KST 기준, 동일 초 병렬 충돌 시 `_<agent>` 접미사)* 로그를 작성하고 [history/INDEX.md](./history/INDEX.md)에 한 줄 요약을 추가한다.
2. **HTML 자동 생성 원칙 (수동 작성 금지):** `.md` 작성/갱신 직후 반드시 `python3 scripts/render_history_html.py`를 실행해 동명 `.html` 및 `history/index.html`을 동기화한다. 외부 CDN 의존을 금지하며, `state/`는 `state/assets/common.{css,js}`(+ 필요 시 `mermaid.min.js`), `history/`는 `history/assets/common.{css,js}`(+ 필요 시 `../state/assets/mermaid.min.js`) 상대 경로 참조를 사용한다.
3. **민감 정보 제외:** `.env` 비밀번호, 토큰, 실제 운영 DB 접속 문자열 등 시크릿은 절대 기록하지 않고 변수명만 남긴다.
4. **DDL/C++ 미제공(`DML-Only`) 모드:** 확정 불가한 컬럼 길이·`NULLABLE`·PK·외부 호출 여부는 추측하지 말고 `확인 필요` 또는 `@LegacyNote("[DDL-INFERRED] ...")`로 기록한다.
5. **SSOT 문서 HTML 동기화 (`state/*.html`):** `state/{call_tree,registry,mapper_requests,review_report}.md` 중 하나라도 생성·수정·초기화한 직후 반드시 `python3 scripts/render_docs_html.py`를 실행해 동명 `.html` 및 `state/index.html`을 동기화한다. *(수동 HTML 편집 금지, Gate 검증 시 `--check` 통과 필수)*
6. **`.phase` 다음 단계 자동 갱신 및 연쇄 실행:** Phase(`DONE`) 또는 Gate(`PASS`)가 정상 종료되면, 다음 진행 단계의 `docs/example/phase.*.example` 규격으로 루트 `.phase` 파일을 자동 갱신(`Input Dir`/`Exclude Dir`는 직전 값 승계)한 뒤 §5.1 규칙에 따라 10초 유예 후 다음 단계를 자동 수행한다. Gate가 `FAIL`/`BLOCKED`이거나 §5.1 `Hard Stop` 이슈가 발생하면 다음 단계로 넘기지 않고 **현재 단계 `.phase` 상태를 유지**한 채 중단 리포트를 작성한다. (`gate3_review` `PASS` 시 갱신·연쇄 종료 및 최종 완료 안내)

---

## 7. 프로젝트 컨텍스트 및 환경 설정 *(구 `GEMINI.md` 통합)*

> **안내:** 모든 Agent(`01`~`06`)는 빌드·SQL·코드 생성·검증 시 아래 기술 스택, 환경 분리 전략, 컨벤션을 최우선 기준으로 동작합니다.

### 7.1 프로젝트 개요
- **목적:** C++ 소스에서 `CALLABLE`로 호출하던 Oracle Package Procedure/Function을 Java(MyBatis) 4계층 Service(`1Lv~4Lv`)로 이관
- **제외 범위:** C++ 비즈니스 로직 자체 및 내부 Dynamic 쿼리 전환 (후속 단계에서 분리 진행)
- **핵심 목표:** `statementType="CALLABLE"` 0건, 단방향 4계층 아키텍처 준수, **Oracle 9i SQL 호환성 보장**, 로컬(XE) 검증 및 원격지(9i) 병행 검증(Diff) 확보

### 7.2 기술 스택 및 이원화 실행 환경

#### 7.2.1 공통 스택 및 버전

| 항목 | 설정 값 | 비고 |
| :--- | :--- | :--- |
| **JDK** | `JDK 11` | `<java.version>11</java.version>` |
| **Spring Boot** | `2.7.18` | JDK 11 지원 Spring Boot 2.7.x 최종 패치 (3.x는 JDK 17+ 필수라 제외) |
| **MyBatis** | `mybatis-spring-boot-starter 2.3.2` | Spring Boot 2.7.x 호환 최종 라인 (`mybatis 3.5.14`, `mybatis-spring 2.1.2`) |
| **Build Tool** | `Maven` | `pom.xml`, `maven-compiler-plugin` source/target 11, 프로파일(`local` / `oracle9i`) 분리 |
| **Base Package** | `dev.wonsama` | `src/main/java/dev/wonsama/` 하위 구조 적용 완료 |
| **Test Framework** | `JUnit 5 (Jupiter)` + `Mockito` + `AssertJ` | `spring-boot-starter-test` (2.7.18) 기본 포함, `@MybatisTest` 지원 |

#### 7.2.2 로컬 vs 원격지 DB/드라이버 분리 전략

| 구분 | 로컬 (`local` 프로파일 — 기본값) | 원격지 (`oracle9i` 프로파일) |
| :--- | :--- | :--- |
| **런타임 스택** | `JDK 11` + `Spring Boot 2.7.18` + `MyBatis 2.3.2` | `JDK 11` + `Spring Boot 2.7.18` + `MyBatis 2.3.2` |
| **대상 DB** | **Docker Oracle Free 23ai** *(`gvenzl/oracle-free:slim-faststart`, ARM64 네이티브)* *(x86_64 호스트는 `oracle-xe:21-slim` 선택 가능)* | **Oracle 9i (9.2.x)** |
| **JDBC 드라이버** | **`ojdbc11` (`23.5.0.24.07`)** *(JDK 11 네이티브, Maven Central 제공)* | **`ojdbc6 11.2.0.4`** *(사내 Nexus / `mvn install:install-file` 관리)* |
| **용도** | 개발, MyBatis 매핑/트랜잭션/단위·통합 테스트 | 실DB PoC, 최종 Oracle-Java 병행 검증(Diff), 운영 배포 |

> **⚠️ 핵심 원칙:** 로컬 검증은 Docker Oracle XE로 수행하지만, **모든 SQL 및 Mapper XML은 반드시 원격지 `Oracle 9i` 문법을 준수**해야 합니다. Oracle XE는 최신 문법을 허용하므로, `06_reviewer_verifier`는 정적 검사 단계에서 Oracle 9i 비호환 문법을 차단해야 합니다.

#### 7.2.3 Oracle 9i 호환성 제약 (Agent 필수 준수)
- **SQL 작성 제약 (`02_core_mapper_lv1`, `06_reviewer_verifier` 필수 확인):**
  - `FETCH FIRST n ROWS ONLY` / `OFFSET ... FETCH` **금지** (12c+) → `ROWNUM` 서브쿼리 페이징 사용
  - `LISTAGG` **금지** (11g R2+) → `XMLAGG` 또는 Java 집계 사용
  - `REGEXP_LIKE` / `REGEXP_REPLACE` / `REGEXP_SUBSTR` **금지** (10g+)
  - `MERGE` 문은 `DELETE WHERE` 절 미지원 (10g+) 및 `WHEN MATCHED` / `WHEN NOT MATCHED` 양쪽 절 필수 (9i 제약)
  - `WITH` 절·`INSERT ALL` 사용 전 원격지 패치 버전(9.0.1 vs 9.2.x) 확인 권장
  - **Oracle 로컬(`ojdbc11`) vs 원격지 Oracle 9i(`ojdbc6`) 동작 차이 유의:** `DATE` 시·분·초 처리, `CLOB`/`BLOB`, `''`→`NULL` 처리, `NUMBER` 정밀도(`BigDecimal`)
- **원격지(`oracle9i`) 실접속 주의사항:**
  - `ojdbc8`/`ojdbc11`은 Oracle 9i에서 `ORA-28040`, `ORA-01017`, `ORA-03120` 등 프로토콜/인증 오류 위험이 높으므로 원격지 프로파일에서는 `ojdbc6 11.2.0.4` 사용
  - `ORA-01017` 발생 시 JVM 옵션 `-Doracle.jdbc.thinLogonCapability=o3` 적용 검토
  - `ORA-28040` 발생 시 원격 DB `sqlnet.ora` 인증 프로토콜 설정 점검
  - 원격지 접속 가능 시점에 접속·트랜잭션·LOB·NULL 바인딩 PoC 필수 수행

### 7.3 확정 컨벤션

#### 7.3.1 `1Lv` 클래스 접미사 (`확정`)
- **`~Select` / `~Update`** 사용 *(`~Insert`, `~Delete` 는 `~Update`에 포함, `*Service` 접미사는 붙이지 않음)*
  - 예: `OrderSelect`, `OrderUpdate`

#### 7.3.2 커스텀 어노테이션 위치 (`확정`)
- **패키지:** `dev.wonsama.common.annotation`
- **`@LegacyRef`:** AS-IS 원본 추적 (`@LegacyRef("PKG_NAME.PROC_NAME")`) — 클래스 및 메서드 필수
- **`@LegacyNote`:** 예외 라벨 및 전환 메모 (`@LegacyNote("[EX-PERF] ...")`) — `[EX-*]` 대상 필수

#### 7.3.3 PL/SQL 예외 → Java 매핑 표준 (`확정 + 권장안`)
- **패키지:** `dev.wonsama.common.exception`
- **설계 원칙:** Spring `@Transactional` 자동 롤백 및 PL/SQL 미처리 예외 전파 동등성 유지를 위해 모든 예외는 **`RuntimeException`을 상속하는 Unchecked 예외**로 정의한다.
- **공통 부모 예외 (권장):** `OraMigrationException` *(필드: `sqlCode`, `legacyRef`, `cause`)* — 모든 전환 예외를 일괄 포착·로깅 가능
- **개별 예외 매핑 규칙 (`Ora` 접두사 + Oracle 오류명 CamelCase + `Exception`):**

| Oracle PL/SQL 예외 | Java 예외 클래스 | 비고 |
| :--- | :--- | :--- |
| `NO_DATA_FOUND` | `OraNoDataFoundException` | `SELECT ... INTO` 미존재 시 (`WHEN NO_DATA_FOUND THEN NULL` 패턴은 `null` 직접 처리 권장) |
| `TOO_MANY_ROWS` | `OraTooManyRowsException` | 단건 조회 다건 반환 시 |
| `DUP_VAL_ON_INDEX` | `OraDupValOnIndexException` | PK/UK 중복 (`DuplicateKeyException` 변환 매핑) |
| `VALUE_ERROR` | `OraValueErrorException` | 타입/길이/변환 오류 |
| `INVALID_NUMBER` | `OraInvalidNumberException` | 숫자 변환 실패 |
| `ZERO_DIVIDE` | `OraZeroDivideException` | 0 나눗셈 |
| `INVALID_CURSOR` | `OraInvalidCursorException` | 유효하지 않은 커서 접근 |
| `CURSOR_ALREADY_OPEN` | `OraCursorAlreadyOpenException` | 이미 열린 커서 재오픈 |
| `RAISE_APPLICATION_ERROR(-20xxx)` | `OraApplicationException` | 사용자 정의 오류 (`errorCode` 보관) |
| `OTHERS` / 기타 미분류 | `OraOthersException` | 원본 `SQLCODE`/`SQLERRM` 및 `cause` 보존 |

#### 7.3.4 `3Lv` 도메인 의존성 계층 전략 (`잠정 — Phase 0 실측 후 확정`)
- 사전 업무 도메인 이해도가 없는 상태이므로, **초기에는 임의의 업무 도메인 트리를 고정하지 않고 아래 절차로 확정**한다:
  1. **초기 패키지 기준:** `3Lv` 클래스는 우선 AS-IS Oracle 패키지명 기준(예: `PKG_ORDER` → `order`)으로 분류한다.
  2. **과도기 호출 규칙:** `3Lv → 3Lv` 호출은 `state/call_tree.md`의 **`Call Depth` 수치 기준(`상위 Depth → 하위 Depth`) 단방향만 허용**하며 동일 Depth·순환 참조를 금지한다.
  3. **Phase 0 자동 도출:** `01_analyzer_labeler`가 호출 그래프(Fan-in/Fan-out)를 위상 정렬하여 아래 잠정 3계층 초안을 `state/call_tree.md`에 제안한다:
     - `Common` (공통/코드/채번 등 Fan-in 최상위) ← `Core` (기준정보/핵심 업무) ← `Process/Settlement` (집계/정산/후처리 등 Fan-out 상위)
  4. **확정 시점:** Phase 0 완료 후 전환 결과물을 바탕으로 실제 업무 도메인을 검증하여 이 절에 최종 계층표를 반영한다.

#### 7.3.5 Oracle `NULL` 바인딩 `jdbcType` 규칙 (`확정`)
- 모든 MyBatis XML 파라미터에는 **`jdbcType`을 개별 명시**한다 (예: `#{memo, jdbcType=VARCHAR}`).
- 보조 안전망으로 `application.yml`에 `mybatis.configuration.jdbc-type-for-null: 'NULL'` 설정을 권장하되, 개별 파라미터 `jdbcType` 명시를 대체하지 않는다.

| Oracle 컬럼 타입 | MyBatis `jdbcType` | 주의사항 |
| :--- | :--- | :--- |
| `VARCHAR2`, `NVARCHAR2` | `VARCHAR` | Oracle에서 빈 문자열 `''`은 `NULL`로 취급됨 |
| `CHAR`, `NCHAR` | `CHAR` | 고정 길이 공백 패딩 비교 주의 |
| `NUMBER`, `INTEGER`, `FLOAT` | `NUMERIC` | 정수·소수 모두 안전 (금액/정밀도 계산은 `BigDecimal` 권장) |
| `DATE` (날짜만) | `DATE` | 시·분·초가 잘릴 수 있음 |
| `DATE` (시·분·초 포함) / `TIMESTAMP` | **`TIMESTAMP`** | Oracle `DATE`는 시·분·초를 포함하므로 타임스탬프 컬럼은 `TIMESTAMP` 필수 |
| `CLOB` | `CLOB` | `ojdbc6` 대용량 바인딩 테스트 필요 |
| `BLOB`, `RAW` | `BLOB` *(또는 `VARBINARY`)* | `ojdbc6` 바이트 배열 처리 검증 필요 |

#### 7.3.6 잔여 확인 항목 (`TBD`)
- [ ] **AS-IS 소스 경로 입력:** Oracle PL/SQL 패키지(`.pks`/`.pkb`) 및 C++ 호출처 경로 지정 후 Phase 0 착수
- [x] **로컬 Docker Oracle 이미지 및 compose 확정:** Apple Silicon(ARM64) 호스트 기준 `gvenzl/oracle-free:slim-faststart` + `docker-compose.yml` 구성 완료 (`FREEPDB1`, `1521`)
- [ ] **`3Lv` 최종 업무 도메인 계층표 확정:** Phase 0 Call Tree 분석 및 전환 결과물 확인 후 7.3.4절 갱신
- [ ] **원격지 Oracle 9i 실접속 검증:** 원격 접속 가능 시점에 `ojdbc6 11.2.0.4` PoC 및 Gate 3 실DB Diff 테스트 수행

### 7.4 빌드 및 테스트 명령
```bash
# 로컬 (Docker Oracle Free 23ai / ojdbc11 — 기본 프로파일, ./mvnw 권장)
./mvnw test-compile -Plocal
./mvnw test -Plocal

# 로컬 Docker Oracle 기동
cp .env.example .env   # 필요 시 비밀번호 변경
docker compose up -d

# 원격지 빌드 (Oracle 9i / ojdbc6 11.2.0.4)
./mvnw clean package -Poracle9i -DskipTests
# 원격지 인증 호환 옵션 필요 시:
# ./mvnw test -Poracle9i -DargLine="-Doracle.jdbc.thinLogonCapability=o3"

# CALLABLE 정적 스캔 (Gate 검증 시 공통 사용)
grep -rn 'statementType\s*=\s*"CALLABLE"' src/ || echo "CALLABLE 0건 확인"

# Oracle 9i 비호환 SQL 간이 정적 스캔 (Gate 검증 보조)
grep -rniE 'FETCH\s+FIRST|OFFSET\s+.*\s+ROWS|LISTAGG|REGEXP_(LIKE|REPLACE|SUBSTR|INSTR)' src/main/resources/mapper/ || echo "Oracle 9i 비호환 키워드 0건"
```

### 7.5 디렉터리 구조 기준
- 기본 구조는 [C. Directory tree.txt](./docs/plan/C.%20Directory%20tree.txt)를 따르며 `Base Package` `dev.wonsama`가 적용됨:
  - `src/main/java/dev/wonsama/{dto, mapper, service/lv1..lv4}` *(Mapper는 `~ReadMapper` / `~CudMapper` 2종 물리 분리)*
  - 공통 유틸(구현 완료): `src/main/java/dev/wonsama/common/{annotation, config, exception}`
  - `src/main/resources/mapper/` *(`~ReadMapper.xml` / `~CudMapper.xml` 2종 물리 분리)*
  - `src/test/java/dev/wonsama/`
- AS-IS Oracle PL/SQL 소스 및 C++ 호출처 경로: `TBD`

---

## 8. `Wave ↔ Phase` 용어 매핑 및 멀티 작업자 병렬 운영 원칙

### 8.1 구 `Wave` ↔ 신 `Phase` 매핑 (설계서·과거 이력 호환)
`docs/plan/`(수정 금지 설계서) 및 과거 `history/*.md`에 남아 있는 `Wave` 표기는 아래 `Phase`와 동일합니다.

| 신 `Phase` (표준) | `stage` 키 | 구 `Wave` (호환) | 역할 (병렬 모델) |
| :--- | :--- | :--- | :--- |
| **Phase 0** | `phase0_analyze` | `wave0_analyze` | 전체 AS-IS 분석, `Call Depth`, `Owner`·`Shared` 확정 (중앙 1회) |
| **Phase 1** | `phase1_shared` | `wave1_lv1_lv2` | 공유 기반(`Fan-in ≥ 2` 테이블 `1Lv`/DTO + 공용 `2Lv` 유틸 + 계약 스텁) 선병합 |
| **Phase 2** | `phase2_slice` | `wave2_lv3` | 담당자별 도메인 수직 슬라이스 병렬 (`전용 1Lv → 2Lv → 3Lv → 4Lv` End-to-End) |
| **Phase 3** | `phase3_integrate` | `wave3_lv4` | 전체 통합 검증 및 실DB `Oracle-Java Diff` Gate |

### 8.2 N명 동시 작업 및 Git 브랜치/CI 원칙
- **Phase 2 작업 분배:** `python3 scripts/plan_phase2_slices.py --owners <id1,id2,...>`로 `state/phase2_plan.md`와 담당자별 `state/slices/<domain>.phase`를 생성한다. 각 작업자는 `cp state/slices/<domain>.phase .phase && /phase`로 자기 슬라이스만 수행한다.
- **단일 소유권 및 요청 위임:** `Shared` 및 타 도메인 객체는 **Read-Only**로 재사용만 허용한다. 누락 쿼리는 단일 `state/mapper_requests.md` 대신 **`state/requests/REQ-<domain>-<seq>.md`** 개별 파일로 위임한다.
- **파생 파일 충돌 방지:** 작업 브랜치(`phase<N>/<owner>[/<domain>]`)에서는 `state/*.html`, `history/*.html`, `history/INDEX.md`를 커밋하지 않는다. 개별 로그(`history/YYYYMMDD_HHMMSS_<stage>_<owner>.md`)만 추가하고, `INDEX.md`/HTML은 `main` 통합 시 재생성한다.
- **브랜치 자동화 (`scripts/phase_git.py`):**
  - 시작: `python3 scripts/phase_git.py start --phase <0|1|2|3|gate*> --owner <owner> [--domain <domain>]` (clean tree 확인 → `fetch origin main` → 브랜치 분기)
  - 종료: `python3 scripts/phase_git.py finish --owner <owner> --allow <경로접두사> --message "<msg>" [--push] [--pr]` (파생 파일 및 범위 외 수정 차단 후 커밋/Push/PR 생성)
  - **`main` 직접 푸시 및 무인 직머지 금지:** 병합은 GitHub Actions 통합 Gate(`.github/workflows/integration-gate.yml`) 통과 + 충돌 0건 조건 하에서만 수행한다.
