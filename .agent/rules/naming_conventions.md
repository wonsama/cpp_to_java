# Naming Conventions (네이밍 및 추적 규칙)

모든 Agent(`01`~`06`)가 공통으로 준수하는 네이밍 규칙입니다.

## 1. Service 계층 네이밍 (4-Level)

| 계층 | 패키지 경로 | 클래스 접미사 | 비고 |
| :--- | :--- | :--- | :--- |
| **1Lv** | `service/lv1/` | `~Select`, `~Update` *(또는 `~Insert`, `~Delete`)* | 테이블(도메인) 단위로 묶어 Bean 과다 생성 방지 (`*Service` 접미사 미사용 확정) |
| **2Lv** | `service/lv2/` | `~Procedure`, `~Function` | 내부 프로시저/함수 호출 없는 Leaf 로직 |
| **3Lv** | `service/lv3/` | `~Facade` | 기존 `~Process` 대체 |
| **4Lv** | `service/lv4/` | `~Orchestrator` | 기존 `~MixIn` 대체 |

## 2. Mapper & XML 물리 분리 규칙 (`~ReadMapper` / `~CudMapper` 필수)

모든 Main Table은 단일 `~Mapper`가 아닌 **`~ReadMapper` / `~CudMapper` 2종으로 물리 분리**하여 작성합니다. (재수행·신규 전환 시에도 단일 `~Mapper` 생성 금지)

| 구분 | 파일명 규칙 | 허용 XML 태그 | 필수 메서드/XML ID 접두사 | 예시 |
| :--- | :--- | :--- | :--- | :--- |
| **Read (R)** | `~ReadMapper.java` / `~ReadMapper.xml` | `<select>` 전용 (`<insert>/<update>/<delete>` 금지) | `selectOne*`, `selectList*`, `selectCount*` | `selectOneOrderById`, `selectListOrdersByCond`, `selectCountOrders` |
| **CUD** | `~CudMapper.java` / `~CudMapper.xml` | `<insert>`, `<update>`, `<delete>` 전용 (`<select>` 금지) | `insert*`, `update*`, `delete*`, `merge*` | `insertOrder`, `updateOrderStatus`, `deleteOrderById`, `mergeOrderSummary` |

- **`[RW-PRIMARY]` 주의:** `SELECT ... FOR UPDATE` 및 `SEQUENCE.NEXTVAL` 조회는 `<select>` 태그이므로 `~ReadMapper`에 배치하되, 추후 R/W DataSource 물리 분리 시 Primary(RW) 커넥션을 타야 하므로 XML 주석 및 `@LegacyNote("[RW-PRIMARY] ...")`로 표시합니다.
- `1Lv` `~Select`는 `~ReadMapper`만, `~Update`는 `~CudMapper`만 주입받아 호출합니다.

## 3. DTO 네이밍 (역할 기반)

단순 번호(`mainTable01In`, `mainTable02Out`) 사용을 금지하고 **행위(역할) + 파라미터 성격**으로 명명합니다.

| 성격 | 접미사 | 예시 |
| :--- | :--- | :--- |
| 조회 조건 | `*Cond` | `OrderSearchCond` |
| 등록/변경/삭제 요청 | `*Req` | `OrderInsertReq`, `OrderStatusUpdateReq` |
| 결과 반환/요약 | `*Res` | `OrderSummaryRes`, `OrderDetailRes` |

- **IN/OUT 분리:** PL/SQL의 `IN/OUT` 겸용 파라미터는 Java에서 입력 파라미터(`*Req`/`*Cond`)와 반환 객체(`*Res`)로 명확히 분리합니다.

## 4. AS-IS 추적성 (`@LegacyRef`, `@LegacyNote`)

- 모든 전환 클래스 및 메서드 상단에 Javadoc과 `@LegacyRef("PKG_NAME.PROC_NAME")` (`dev.wonsama.common.annotation`)를 명시하여 원본 Oracle 패키지·프로시저를 추적할 수 있도록 합니다.
- 예외 라벨(`[EX-*]`)이 부여된 구간은 `@LegacyNote("[EX-PERF] ...")` (`dev.wonsama.common.annotation`) 주석과 대체안/근거를 반드시 함께 기록합니다.

## 5. MyBatis XML 바인딩 규칙

- Oracle `NULL` 바인딩 가능성이 있는 모든 파라미터에는 `jdbcType`을 명시합니다 (상세 매핑은 `AGENTS.md` 7.3.5절 기준, 예: `#{memo, jdbcType=VARCHAR}`, `#{amount, jdbcType=NUMERIC}`, 시·분·초 포함 `DATE`는 `TIMESTAMP`).
- `statementType="CALLABLE"` 사용은 전면 금지합니다.
- 모든 MyBatis SQL은 로컬 검증 DB(Oracle XE) 기준이 아닌 **원격지 `Oracle 9i` 문법**을 준수합니다.
