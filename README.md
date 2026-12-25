# cpp_to_java — Oracle PL/SQL → Java(MyBatis) 전환 프로젝트

기존 C++ 소스에서 `CALLABLE` 방식으로 호출하던 Oracle Package Procedure/Function을 **MyBatis 기반 Java 4계층 Service 아키텍처**로 이관하기 위한 프로젝트입니다.

- **전환 목표:** `statementType="CALLABLE"` **0건**, 단방향 4계층 Service 규율 확립, **Oracle 9i SQL 호환성 보장**, AS-IS Oracle vs TO-BE Java 병행 검증(Diff) 확보
- **제외 범위:** C++ 비즈니스 로직 자체 및 내부 Dynamic 쿼리 전환 (후속 단계에서 분리 진행)

---

## 1. 기술 스택 및 이원화 실행 환경

### 공통 스택

| 항목 | 버전 / 설정 | 비고 |
| :--- | :--- | :--- |
| **JDK** | `JDK 11` (Temurin `11.0.33.1`) | `pom.xml` `<maven.compiler.release>11</maven.compiler.release>` |
| **Spring Boot** | `2.7.18` | JDK 11 지원 Spring Boot 2.7.x 최종 패치 |
| **MyBatis** | `mybatis-spring-boot-starter 2.3.2` | `mybatis 3.5.14`, `mybatis-spring 2.1.2` |
| **Build Tool** | `Maven 3.9.9` (`./mvnw` Wrapper) | 시스템 패키지 영향 없이 재현 가능한 빌드 |
| **Base Package** | `dev.wonsama` | `src/main/java/dev/wonsama/` |
| **Test Framework** | `JUnit 5` + `Mockito` + `AssertJ` | `spring-boot-starter-test`, `@MybatisTest` 지원 |

### 로컬 vs 원격지 DB/드라이버 분리 (Maven 프로파일)

| 구분 | 로컬 (`-Plocal`, 기본값) | 원격지 (`-Poracle9i`) |
| :--- | :--- | :--- |
| **대상 DB** | **Docker Oracle Free 23ai** (`gvenzl/oracle-free:slim-faststart`, `FREEPDB1`) | **Oracle 9i (9.2.x)** |
| **JDBC 드라이버** | `ojdbc11:23.5.0.24.07` (Maven Central) | `ojdbc6:11.2.0.4` (사내 Nexus / `mvn install:install-file`) |
| **용도** | 개발, MyBatis 매핑/트랜잭션/단위·통합 테스트 | 실DB PoC, 최종 Oracle-Java Diff 검증, 운영 배포 |

> **Apple Silicon (`arm64`) 안내:** `gvenzl/oracle-xe`는 `x86_64` 전용(에뮬레이션 필요·불안정)이므로, 로컬 환경은 네이티브 ARM64를 지원하는 `gvenzl/oracle-free:slim-faststart`로 구성했습니다. `x86_64` 호스트에서는 `oracle-xe:21-slim` 선택도 가능합니다.

> **⚠️ Oracle 9i 호환성 원칙:** 로컬 Oracle Free 23ai는 최신 SQL 문법을 허용하지만, **모든 SQL 및 Mapper XML은 반드시 원격지 `Oracle 9i` 문법을 준수**해야 합니다. (`FETCH FIRST`, `OFFSET ... FETCH`, `LISTAGG`, `REGEXP_*`, `MERGE ... DELETE` 등 금지)

---

## 2. 로컬 환경 설정 및 실행

### 2.1 JDK 11 선택 (macOS)

기본 JDK를 변경하지 않고 현재 터미널 세션에서만 JDK 11을 사용하려면:

```bash
# 현재 터미널 세션에서만 JDK 11 적용
export JAVA_HOME="$(/usr/libexec/java_home -v 11)"
java -version
```

### 2.2 로컬 Docker Oracle 기동

```bash
# 1) 환경 변수 파일 생성 (필요 시 비밀번호 수정, .env는 .gitignore 대상)
cp .env.example .env

# 2) 컨테이너 기동 (최초 실행 시 이미지 다운로드 및 초기화 소요)
docker compose up -d

# 3) 헬스체크 확인
docker compose ps
```

- 기본 접속 정보: `jdbc:oracle:thin:@//localhost:1521/FREEPDB1` (`.env`의 `ORACLE_PORT`, `ORACLE_APP_USER`, `ORACLE_APP_PASSWORD` 참조)

### 2.3 빌드 및 테스트

```bash
# 로컬 프로파일 (-Plocal 기본값, Docker Oracle / ojdbc11)
./mvnw test-compile -Plocal
./mvnw test -Plocal

# DB 접속 스모크 테스트 (실행 중인 Docker Oracle + .env 로드 필요)
set -a && source .env && set +a
RUN_DB_SMOKE_TEST=true ./mvnw test -Plocal -Dtest=OracleSmokeTest

# 원격지 프로파일 빌드 (Oracle 9i / ojdbc6 11.2.0.4)
./mvnw clean package -Poracle9i -DskipTests

# 원격지 Oracle 9i 인증 호환 옵션 필요 시 (ORA-01017 대응)
./mvnw test -Poracle9i -DargLine="-Doracle.jdbc.thinLogonCapability=o3"
```

원격지 접속 정보는 `src/main/resources/application-oracle9i.yml`에 환경변수로 분리되어 있습니다 (`ORACLE9I_JDBC_URL`, `ORACLE9I_USERNAME`, `ORACLE9I_PASSWORD`).

---

## 3. 정적 검사 명령 (품질 게이트)

```bash
# CALLABLE 잔존 여부 검사 (0건 기준)
grep -rn 'statementType\s*=\s*"CALLABLE"' src/ || echo "CALLABLE 0건 확인"

# Oracle 9i 비호환 SQL 간이 정적 스캔
grep -rniE 'FETCH\s+FIRST|OFFSET\s+.*\s+ROWS|LISTAGG|REGEXP_(LIKE|REPLACE|SUBSTR|INSTR)' src/main/resources/mapper/ || echo "Oracle 9i 비호환 키워드 0건"
```

---

## 4. 4계층 Service 아키텍처 & 6-Agent 운영

### 4계층 단방향 호출 규칙

| 계층 | 패키지 | 네이밍 규칙 | 허용 호출 대상 | 금지 사항 |
| :--- | :--- | :--- | :--- | :--- |
| **1Lv** | `service/lv1/` | `~Select`, `~Update` *(또는 `~Insert`, `~Delete`)* | `Mapper` | 타 Service 호출 금지, 복잡한 분기 금지 |
| **2Lv** | `service/lv2/` | `~Procedure`, `~Function` (Leaf) | `1Lv` | `Mapper` 직접 호출 금지, 타 `2Lv+` 호출 금지 |
| **3Lv** | `service/lv3/` | `~Facade` (구 `~Process`) | `1Lv`, `2Lv`, 단방향 하위 `3Lv` | `Mapper` 직접 호출 금지, `4Lv` 호출 금지, 순환 참조 금지 |
| **4Lv** | `service/lv4/` | `~Orchestrator` (구 `~MixIn`) | `1Lv` ~ `3Lv` | `Mapper` 직접 호출 금지, `4Lv` 상호 호출 금지 |

### Wave별 6-Agent 전환 절차

| Wave | 투입 Agent | 산출물 / 역할 | 게이트 |
| :--- | :--- | :--- | :--- |
| **Phase 0** | `01_analyzer_labeler` | Call Tree, Depth, `1Lv~4Lv` 분류, `[EX-*]` 라벨링 → `state/call_tree.md`, `state/registry.md` 초기화 | 미확인 호출 0건 |
| **Phase 1** | `02_core_mapper_lv1` + `03_leaf_logic_lv2` | `Mapper`/XML/DTO/`1Lv` 및 Leaf `2Lv` 병렬 구현 | **Gate 1** (`06_reviewer_verifier`) |
| **Phase 2** | `04_facade_lv3` | 도메인/Depth 오름차순 `3Lv (~Facade)`, `[EX-TX]` `REQUIRES_NEW` 분리 | **Gate 2** (`06_reviewer_verifier`) |
| **Phase 3** | `05_orchestrator_lv4` | C++ 진입점 `4Lv (~Orchestrator)`, 최종 `@Transactional` 경계 | **Gate 3** (`06_reviewer_verifier` + Diff 테스트) |

---

## 5. 주요 코딩 컨벤션 요약

- **Mapper/XML 물리 분리 (2종 필수):** `~ReadMapper` (`<select>` 전용: `selectOne*`, `selectList*`, `selectCount*`) / `~CudMapper` (`<insert>/<update>/<delete>` 전용: `insert*`, `update*`, `delete*`, `merge*`) — `FOR UPDATE` 및 `SEQUENCE.NEXTVAL` 조회는 `~ReadMapper` 배치 + `[RW-PRIMARY]` 주석 표기
- **DTO 네이밍** (역할 기반): `*Cond` (조회 조건), `*Req` (요청), `*Res` (결과 반환) — `IN/OUT` 겸용 파라미터는 입력/반환으로 분리
- **AS-IS 추적 어노테이션** (`dev.wonsama.common.annotation`): `@LegacyRef("PKG_NAME.PROC_NAME")`, `@LegacyNote("[EX-PERF] ...")`
- **PL/SQL 예외 매핑** (`dev.wonsama.common.exception`): `RuntimeException` 기반 `OraMigrationException` 하위 예외 사용 (`OraNoDataFoundException`, `OraTooManyRowsException`, `OraDupValOnIndexException`, `OraValueErrorException`, `OraInvalidNumberException`, `OraZeroDivideException`, `OraInvalidCursorException`, `OraCursorAlreadyOpenException`, `OraApplicationException`, `OraOthersException`)
- **Oracle `NULL` 바인딩:** 모든 MyBatis 파라미터에 개별 `jdbcType` 필수 명시 (`VARCHAR`, `CHAR`, `NUMERIC`, `DATE`, 시·분·초 포함 시 `TIMESTAMP`, `CLOB`, `BLOB`)
- **예외 라벨 표준:** `[EX-PERF]`, `[EX-DBFUNC]`, `[EX-TX]`, `[EX-DYN]`, `[EX-DEAD]` (상세 기준은 `.agent/rules/exception_labels.md`)

상세 규칙은 [AGENTS.md](./AGENTS.md), [GUIDE.md](./docs/example/GUIDE.md), [.agent/rules/naming_conventions.md](./.agent/rules/naming_conventions.md), [.agent/rules/exception_labels.md](./.agent/rules/exception_labels.md)를 참조하세요.

---

## 6. 디렉터리 구조

```text
cpp_to_java/
├── AGENTS.md                          # 전역 규칙·기술 스택·환경 전략·컨벤션 통합 (구 GEMINI.md 포함)
├── .phase.example                      # Phase 0 기본 .phase 템플릿 (.wave는 커밋 제외)
├── .env.example                       # 로컬/원격지 환경변수 템플릿 (.env는 커밋 제외)
├── state/                             # 전환 작업 동적 상태(SSOT) 및 오프라인 뷰어
│   ├── assets/                        # 공용 CSS/JS 및 오프라인 mermaid.min.js
│   ├── call_tree.md / .html           # 01 작성: Call Tree, Depth, 계층 분류, [EX-*]
│   ├── registry.md / .html            # 01 초기화 / 02 갱신: 1Lv 메서드·DTO 중앙 레지스트리
│   ├── mapper_requests.md / .html     # 03~05 요청 / 02 처리: 쿼리 추가 요청 큐
│   ├── review_report.md / .html       # 06 작성: Gate 1~3 PASS/FAIL 및 수정 지시서
│   └── index.html                     # 상태 문서 허브 대시보드
├── history/                           # 작업 수행 이력 아카이브 (KST 파일명, INDEX.md, _template.md)
│   └── assets/                        # 이력 뷰어 공용 CSS/JS
├── README.md                          # 프로젝트 안내 및 실행 가이드
├── pom.xml                            # Maven 설정 (-Plocal / -Poracle9i 프로파일)
├── mvnw, mvnw.cmd, .mvn/              # Maven Wrapper (3.9.9)
├── docker-compose.yml                 # 로컬 Oracle Free 23ai (ARM64 네이티브)
├── .env.example                       # 로컬/원격지 환경변수 템플릿 (.env는 커밋 제외)
├── docker/oracle/init/                # 로컬 DB 초기화 SQL
├── .agent/
│   ├── agents/                        # 01~06 Agent 시스템 프롬프트
│   ├── rules/                         # 네이밍 규칙 및 예외 라벨 기준
│   ├── skills/phase/                   # .phase 규격 검증 및 실행 스킬 (validate_phase.py 포함)
│   └── workflows/                     # Phase 0~3 실행 워크플로
├── docs/
│   ├── plan/                          # 기존 설계/전략 문서 (A~D2, 수정 금지)
│   ├── sample/                        # 분석 입력 샘플 (archived/ 포함)
│   └── example/                       # GUIDE.md 및 단계별 phase.*.example 템플릿
└── src/
    ├── main/
    │   ├── java/dev/wonsama/
    │   │   ├── Application.java       # Spring Boot 진입점
    │   │   ├── common/                # annotation, config, exception
    │   │   ├── dto/                   # 역할 기반 DTO (*Cond, *Req, *Res)
    │   │   ├── mapper/                # Main Table 기준 ~ReadMapper / ~CudMapper (2종 물리 분리)
    │   │   └── service/lv1..lv4/      # 4계층 Service
    │   └── resources/
    │       ├── application*.yml       # 공통 / local / oracle9i 설정
    │       └── mapper/                # Main Table 기준 ~ReadMapper.xml / ~CudMapper.xml
    └── test/java/dev/wonsama/         # 단위/통합 및 Oracle-Java Diff 검증 테스트
```

---

## 7. 기준 문서

- 설계/전략 문서:
  - [A. 전환 전략 및 설계 가이드.md](./docs/plan/A.%20전환%20전략%20및%20설계%20가이드.md)
  - [B. Agent 분리 및 병렬 전환 운영 계획.md](./docs/plan/B.%20Agent%20분리%20및%20병렬%20전환%20운영%20계획.md)
  - [B1~B6 Agent 명세](./docs/plan/)
  - [C. Directory tree.txt](./docs/plan/C.%20Directory%20tree.txt)
  - [D. Java(MyBatis) 6-Agent 전환 작업 절차서.md](./docs/plan/D.%20Java(MyBatis)%206-Agent%20전환%20작업%20절차서.md)
  - [D1. 작업 절차.svg](./docs/plan/D1.%20작업%20절차.svg) / [D2. 계층별 호출 허용 방향.svg](./docs/plan/D2.%20계층별%20호출%20허용%20방향.svg)
- 실행 가이드 & 이력: [GUIDE.md](./docs/example/GUIDE.md) · [phase 스킬](./.agent/skills/phase/SKILL.md) · [history/INDEX.md](./history/INDEX.md) *(대시보드: [history/index.html](./history/index.html))*
- 공유 상태 문서 (SSOT): [call_tree.md](./state/call_tree.md) · [registry.md](./state/registry.md) · [mapper_requests.md](./state/mapper_requests.md) · [review_report.md](./state/review_report.md) *(대시보드: [state/index.html](./state/index.html), 동기화: `python3 scripts/render_docs_html.py && python3 scripts/render_history_html.py`, 오프라인 Mermaid: `state/assets/mermaid.min.js` v11.4.1)*

---

## 8. 향후 진행 체크리스트

- [x] `AGENTS.md` / `.agent/` (6-Agent 프롬프트·규칙·워크플로) 세팅 *(구 `GEMINI.md` 통합 완료)*
- [x] Spring Boot `2.7.18` + MyBatis `2.3.2` + Maven Wrapper (`3.9.9`) + `local`/`oracle9i` 프로파일 구성
- [x] 공통 어노테이션(`@LegacyRef`, `@LegacyNote`) 및 `Ora*Exception` 예외 체계 구현·단위 테스트 통과
- [x] 로컬 JDK 11 (`Temurin 11.0.33.1`) 설치 및 JDK 11 런타임 테스트 통과
- [x] 로컬 Docker Oracle Free 23ai `docker-compose.yml` 구성
- [x] Docker Desktop 기동 → `docker compose up -d` 및 DB 접속 스모크 테스트 (`OracleSmokeTest` 3/3 PASS)
- [ ] AS-IS Oracle PL/SQL(`.pks`/`.pkb`) 및 C++ 호출처 경로 입력
- [ ] Phase 0 (`01_analyzer_labeler`) 착수 및 `3Lv` 도메인 계층 확정
- [ ] Phase 1~3 전환 및 Gate 1~3 검증 통과
- [ ] 원격지 Oracle 9i 접속 가능 시 `ojdbc6 11.2.0.4` PoC 및 최종 Diff 검증
