# Oracle PL/SQL → Java(MyBatis) 전환 Agent 분리 및 운영 계획

## 1. 목적 및 기본 원칙
- **전환 목표:** 기존 C++ 소스에서 호출하던 Oracle 패키지 프로시저/함수를 `CALLABLE` 없이 Java Service 계층(`Service / Mapper / XML / DTO`)으로 100% 전환한다.
- **작업 방식:** **Bottom-up(하향식 의존성 분석 → 상향식 구현)** 및 단계별 병렬 작업으로 전환 속도를 높이고, Agent 간 코드 충돌·중복 생성·순환 참조를 방지한다.
- **4계층 Service 아키텍처:**
  - `1Lv (~Select / ~Update)`: 단일 Main Table 기준 CRUD 래핑 (`Mapper`만 호출)
  - `2Lv (~Procedure / ~Function)`: 내부에서 다른 프로시저/함수를 호출하지 않는 Leaf 로직 (`1Lv`만 호출)
  - `3Lv (~Facade)`: 단일 도메인 내에서 `1Lv`, `2Lv`를 조합하는 중간 진입점 (기존 `~Process` 대체)
  - `4Lv (~Orchestrator)`: 여러 `3Lv` 이하 계층을 가로질러 최종 흐름과 `@Transactional`을 조율하는 최상위 계층 (기존 `~MixIn` 대체)
- **핵심 제약:**
  - `statementType="CALLABLE"` 사용을 금지한다.
  - 하위 계층의 상위 계층 호출 및 순환 참조를 엄격히 금지한다.
  - 예외가 불가피한 구간은 `[EX-*]` 라벨과 대체안을 Call Tree 및 `@LegacyNote`에 반드시 기록한다.
  - Mapper는 현재 단일 테이블 단위로 구성하되, 추후 R/CUD 물리 분리가 가능하도록 메서드/XML ID 접두사(`select*`, `insert*`, `update*`, `delete*`, `merge*`)를 통일한다.

---

## 2. 병렬 작업 단계 (Wave) 분할 전략

| 단계 | 대상 계층 | 병렬화 단위 | 투입 Agent | 통과 게이트 (Gate) |
| :--- | :--- | :--- | :--- | :--- |
| **0단계 (사전)** | 전체 AS-IS | 단일 기준선 | `1. Analyzer & Labeler` | Call Tree, `1Lv~4Lv` 분류, `[EX-*]` 라벨링, 중앙 레지스트리 생성 완료 |
| **1차 변환** | `1Lv`, `2Lv` | 테이블별(`1Lv`) / 프로시저별(`2Lv`) 병렬 | `2. Core Mapper/1Lv`, `3. Leaf Logic(2Lv)` | `6. Reviewer` 통과 (`CALLABLE` 0건, 중복 쿼리 없음, 단방향 의존성 확인) |
| **2차 구성** | `3Lv (~Facade)` | 도메인/Call Depth별 병렬 | `4. Facade(3Lv)` | `6. Reviewer` 통과 (동일 계층 순환 참조 0건, 트랜잭션 경계 점검 완료) |
| **3차 구성** | `4Lv (~Orchestrator)` | 단일 또는 소수 정예 | `5. Orchestrator(4Lv)` | `6. Reviewer` 최종 통과 (C++ 진입점 매핑, Oracle-Java Diff 테스트 확보) |

---

## 3. Agent 구성 및 역할 매트릭스

| Agent 명 | 핵심 역할 | 쓰기 권한 범위 | 금지 사항 |
| :--- | :--- | :--- | :--- |
| **1. Analyzer & Labeler** | PL/SQL 파싱, Call Tree·Depth 산출, `1Lv~4Lv` 지정, `[EX-*]` 라벨링, 레지스트리 초기화 | `docs/call_tree.md`, `docs/registry.md` | Java/XML 소스 코드 직접 작성 금지 |
| **2. Core Mapper/1Lv** | Main Table 기준 `Mapper.java`, `Mapper.xml`, `DTO`, `1Lv(~Select/~Update)` 구현 및 레지스트리 갱신 | `mapper/`, `dto/`, `service/lv1/`, `docs/registry.md` | 비즈니스 분기 로직 작성 금지, `CALLABLE` 사용 금지 |
| **3. Leaf Logic (2Lv)** | Leaf 프로시저/함수를 `1Lv` 조합으로 전환 (`2Lv ~Procedure/~Function`) | `service/lv2/` | `Mapper` 직접 호출 금지, 타 `2Lv` 이상 호출 금지 |
| **4. Facade (3Lv)** | 도메인 내 `1Lv`, `2Lv`를 조합해 `3Lv(~Facade)` 구현 및 예외 변환 | `service/lv3/` | `Mapper` 직접 호출 금지, `4Lv` 호출 금지 |
| **5. Orchestrator (4Lv)** | C++ 진입점 기준 `3Lv` 이하 조합, 최종 `@Transactional` 및 `REQUIRES_NEW` 경계 설정 | `service/lv4/` | `4Lv` 간 상호 호출 금지, `Mapper` 직접 호출 금지 |
| **6. Reviewer & Verifier** | `CALLABLE` 스캔, 계층 위반·순환 참조 검사, 네이밍 점검, 병행 검증(Diff) 테스트 생성 | `src/test/`, `docs/review_report.md` | 프로덕션 코드 임의 수정 금지 (이슈 리포트 및 반려 처리) |

---

## 4. 병렬 충돌 방지 규칙
1. **중앙 레지스트리(`docs/registry.md`) 선조회 의무:** 모든 개발 Agent는 코드 생성 전 레지스트리를 먼저 읽고 기존 `1Lv` 메서드와 `DTO`를 재사용한다.
2. **쿼리 추가 위임:** `2Lv~4Lv` Agent가 필요한 쿼리를 찾지 못하면 `mapper/*.xml`을 직접 수정하지 않고, `docs/mapper_requests.md`에 요청 항목을 남겨 `2. Core Mapper/1Lv` Agent가 처리하도록 한다.
3. **예외 라벨 표준:**
   - `[EX-PERF]`: 대용량 `BULK COLLECT / FORALL`, Cursor 루프 (집합 연산 또는 Batch 전환 대상)
   - `[EX-DBFUNC]`: DB 전용 함수, 시퀀스, 암호화 패키지
   - `[EX-TX]`: 루프 내 `COMMIT/ROLLBACK`, `PRAGMA AUTONOMOUS_TRANSACTION`
   - `[EX-DYN]`: `EXECUTE IMMEDIATE` 등 동적 SQL
   - `[EX-DEAD]`: 호출처 없는 미사용 로직 (전환 제외)