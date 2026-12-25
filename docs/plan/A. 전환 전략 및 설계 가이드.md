# Oracle Package Procedure/Function Java 전환 전략 및 설계 가이드

## 1. 개요 및 목표
* **배경 및 범위:**
  * 기존 C++ 소스의 비즈니스 로직 및 내부 Dynamic 쿼리 전환은 추후 단계로 분리하여 진행.
  * 본 작업의 핵심 범위는 기존 C++ 소스에서 `CALLABLE` 방식으로 호출하던 **Oracle Package Procedure 및 Function을 Java Service 레벨로 이관**하는 것임.
* **핵심 목표:**
  1. MyBatis를 활용하여 **`CALLABLE` 호출을 100% 제거** (부득이한 예외 구간은 별도 라벨링 및 대체안 기록).
  2. `Service` / `Mapper` / `XML` / `DTO` 기반의 계층형 Java 아키텍처 구축.
  3. 명확한 4계층 Service 분리를 통한 **순환 참조 원천 차단** 및 단방향 호출 규율 확립.
  4. **Call Tree 선행 분석 및 Labeling**을 통한 안전한 **상향식(Bottom-up)** 구현 진행.

---

## 2. 전환 아키텍처 (4-Level Service)

순환 참조 방지와 유지보수성 확보를 위해 Service 계층을 **1Lv ~ 4Lv**로 엄격히 분리하며, **단방향 호출(`상위 → 하위`)**만 허용합니다. 하위가 상위 레벨을 호출하거나 동일 계층 간 순환 호출하는 것은 금지합니다.

| 계층 | 네이밍 규칙 | 역할 및 책임 | 허용 호출 대상 | 금지 사항 |
| :--- | :--- | :--- | :--- | :--- |
| **1Lv** | `~Select`, `~Update` *(또는 `~Insert`, `~Delete`)* | 단일 Main Table 기반의 순수 CRUD 래핑, 파라미터 검증, 단건/다건 조회 및 변경 | `Mapper` | 타 Service 호출 금지 |
| **2Lv** | `~Procedure`, `~Function` | 내부에서 다른 프로시저/함수를 호출하지 않는 **단위(Leaf) PL/SQL 로직** 구현 | `1Lv` Service | `2Lv` 이상 호출 금지, `Mapper` 직접 호출 금지 |
| **3Lv** | `~Facade` *(기존 `~Process` 대체)* | 단일 업무/도메인 내에서 `1Lv`, `2Lv`를 조합하여 제공하는 **중간 진입점** | `1Lv`, `2Lv` Service *(필요시 단방향 도메인 규칙 하에 허용)* | `4Lv` 호출 금지, 동일 깊이 순환 호출 금지 |
| **4Lv** | `~Orchestrator` *(기존 `~MixIn` 대체)* | 여러 `3Lv` 이하 계층을 가로질러 **전체 비즈니스 흐름과 최종 트랜잭션(`@Transactional`)을 조율**하는 최상위 계층 | `1Lv` ~ `3Lv` Service | `4Lv` 간 상호 호출 금지 |

> **설계 유의사항:**
> * **`1Lv` 구성:** 테이블(도메인) 단위로 클래스(`OrderSelectService`, `OrderUpdateService`)를 묶고, 내부 메서드로 각 쿼리를 노출하여 빈(Bean) 과다 생성을 방지합니다.
> * **`3Lv` 호출 깊이 관리:** 중첩 호출이 많은 패키지의 경우 `3Lv` 내부에서도 `공통(Common) ← 업무(Contract) ← 정산(Billing)`과 같은 단방향 의존성 규칙을 적용합니다.
> * **트랜잭션(`@Transactional`) 경계:** 원칙적으로 `3Lv` 또는 `4Lv` 진입점에 선언하며, `1Lv`/`2Lv`는 상위 트랜잭션에 참여(`REQUIRED`)합니다.

---

## 3. Mapper / XML / DTO 설계 원칙

### 3.1 Mapper & XML
* **현재 전략:** Main Table 기준 단일 Mapper로 우선 구현하여 개발 생산성과 트랜잭션 가시성을 확보합니다.
* **추후 분리 대비:** 완성도가 높아진 이후 **R(Read) / CUD** 파일로 물리적 분리를 진행할 예정입니다. 이를 위해 현재 단계부터 메서드명 및 XML ID 접두사(Prefix)를 엄격히 통일합니다.
  * **Read (R):** `selectList*`, `selectOne*`, `selectCount*`
  * **CUD:** `insert*`, `update*`, `delete*`, `merge*`
* *(격리 효과: 추후 R/CUD 분리 시 `1Lv` 계층만 수정하면 상위 `2Lv ~ 4Lv`는 영향받지 않음)*

### 3.2 DTO 네이밍 및 AS-IS 추적
* **역할 기반 명명:** `mainTable01In/Out` 같은 단순 번호 대신 **행위(역할) + 파라미터 성격**으로 명명합니다.
  * 예: `MainTableSearchCond`(조회 조건), `MainTableInsertReq`(등록 요청), `MainTableSummaryRes`(결과 요약)
* **IN/OUT 분리:** PL/SQL의 `IN/OUT` 겸용 파라미터는 Java에서 **입력 파라미터와 Return 객체로 명확히 분리**합니다.
* **AS-IS 추적성 확보:** 클래스 및 메서드 상단에 Javadoc 또는 커스텀 어노테이션(`@LegacyRef("PKG_NAME.PROC_NAME")`)을 명시하여 원본 소스 위치를 추적합니다.

---

## 4. `CALLABLE` 100% 제거 원칙 및 예외 라벨링 체계

`CALLABLE` 호출은 **100% 미사용**을 기본 원칙으로 합니다. 다만, 대용량 처리나 DB 고유 기능 등으로 인해 부득이하게 다른 방식의 전환이 필요한 구간에는 아래 **예외 라벨을 Call Tree 시트와 소스 주석에 기록**하고 대체안을 명시합니다.

| 라벨 코드 | 발생 사유 (예시) | 권장 대체안 |
| :--- | :--- | :--- |
| **`[EX-PERF]`** | 대용량 `BULK COLLECT / FORALL`, 수십만 건 Cursor 루프 | SQL 집합 연산(`MERGE`, `INSERT ... SELECT`) 재작성 또는 `ExecutorType.BATCH` / Spring Batch 청크 처리 |
| **`[EX-DBFUNC]`** | DB 내부 전용 함수, 시퀀스 채번, 암호화 패키지 호출 | 단일 `SELECT` 쿼리 래핑(Callable 아님) 또는 Java 암호화 모듈/공통 채번 유틸로 이관 |
| **`[EX-TX]`** | 루프 내부 `COMMIT/ROLLBACK`, `AUTONOMOUS_TRANSACTION` | 별도 트랜잭션 분리 빈(`Propagation.REQUIRES_NEW`) 생성 또는 처리 단위 재설계 |
| **`[EX-DYN]`** | `EXECUTE IMMEDIATE` 등 프로시저 내부 동적 SQL | MyBatis `<if>`, `<choose>`, `<where>` 태그로 정적화 전환 (SQL Injection 보안 검토 병행) |
| **`[EX-DEAD]`** | C++ 및 타 패키지 어디에서도 호출되지 않는 미사용 로직 | 전환 제외 (`DEPRECATED` 라벨링 후 이관 대상에서 드롭) |

---

## 5. 전환 절차 (Bottom-up 방식)

### Step 1. AS-IS 전수 조사 및 Call Tree 구성
* C++ 소스에서 호출하는 Oracle Package Procedure/Function 목록 추출.
* 각 프로시저/함수의 내부 호출 관계(Depth)를 트리 구조로 시각화하고 순환 호출 여부를 식별.
* 아래 권장 컬럼 기준으로 **Call Tree 라벨링 시트** 작성:
  * **식별 정보:** `AS-IS 패키지명`, `프로시저/함수명`, `원본 소스 파일/라인 위치`, `호출하는 C++ 소스 위치`
  * **계층/의존성:** `목표 Java 계층 (1Lv~4Lv)`, `Call Depth`, `하위 호출 대상 목록`, `순환 호출 여부(Y/N)`
  * **로직 특성:** `Main Table`, `CRUD 유형 (R/C/U/D)`, `커서/루프 여부`, `동적 SQL 여부`
  * **트랜잭션/파라미터:** `COMMIT/ROLLBACK 포함`, `AUTONOMOUS_TRANSACTION`, `IN/OUT 파라미터 수`, `REF CURSOR 여부`
  * **전환 관리:** `예외 라벨 ([EX-*])`, `대체안 메모`, `전환 상태 (분석/개발/검증)`

### Step 2. 표준 가이드 수립
* Oracle `NULL` 바인딩 시 `jdbcType` 명시 규칙 수립.
* PL/SQL 예외(`NO_DATA_FOUND`, `TOO_MANY_ROWS`, `OTHERS`)에 대한 Java 반환값(`null` / 빈 리스트 / 커스텀 예외) 매핑 표준 정의.

### Step 3. 상향식(Bottom-up) 구현
1. **기반 구축:** Main Table 기준 `Mapper`, `XML`, `DTO` 작성 (R/CUD 접두사 준수).
2. **`1Lv` 구현:** `~Select`, `~Update` 서비스 구현.
3. **`2Lv` 구현:** 하위 호출이 없는 Leaf `~Procedure`, `~Function` 구현.
4. **`3Lv` 구현:** 도메인 단위로 `1Lv`/`2Lv`를 조합하는 `~Facade` 구현.
5. **`4Lv` 구현:** 전체 흐름과 트랜잭션을 조율하는 `~Orchestrator` 구현 및 C++ 호출부 대체.

### Step 4. 병행 검증 (Shadow / Diff Test)
* 테스트 환경에서 동일한 입력 파라미터로 **기존 Oracle 프로시저**와 **신규 Java Service**를 각각 실행.
* 반환 값 및 DB 변경 결과(`MINUS` 쿼리 등)를 비교하여 100% 동작 동등성 검증.

### Step 5. 고도화 및 정리
* 전환 안정화 및 완성도 확보 후, 단일 `Mapper`를 **R(`~ReadMapper`) / CUD(`~CudMapper`)**로 물리적 분리.
* `[EX-*]` 라벨이 붙은 구간에 대한 성능 튜닝 및 후속 리팩토링 진행.