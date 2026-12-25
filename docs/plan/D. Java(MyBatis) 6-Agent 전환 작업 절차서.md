# Oracle → Java(MyBatis) 6-Agent 전환 작업 절차서

## 1. 초기 세팅 단계 (Setup)
1. **디렉터리 및 문서 배치:** 제공된 스크립트(`setup_agent_workspace.sh` 또는 `.ps1`)를 실행하여 `.agent/`, `docs/`, `AGENTS.md` 기본 구조를 생성한다.
2. **환경 정보 기입:** `GEMINI.md`에 실제 프로젝트의 JDK, Spring Boot, MyBatis, Oracle 버전을 기입한다.
3. **공통 규칙 확정:** `AGENTS.md`와 `.agent/rules/` 하위의 네이밍 규칙 및 예외 라벨 기준을 팀 전체에 공유한다.

---

## 2. Wave 0: AS-IS 분석 및 기준선 확립 (01_analyzer_labeler)
* **실행 방식:** 단일 Agent로 전체 대상 패키지의 기준선을 먼저 확정한다.
* **수행 절차:**
  1. C++ 소스에서 호출하는 Oracle Package Procedure/Function 목록을 입력한다.
  2. `01_analyzer_labeler`가 호출 트리를 분석해 `docs/call_tree.md`에 아래 항목을 채운다.
     - AS-IS 위치, Main Table, CRUD 유형, `IN/OUT/IN OUT`, `REF CURSOR`
     - Call Depth, 목표 계층(`1Lv`~`4Lv`), 순환 호출 여부
     - `COMMIT/ROLLBACK`, `PRAGMA AUTONOMOUS_TRANSACTION`, 동적 SQL 여부
     - 예외 라벨(`[EX-PERF]`, `[EX-DBFUNC]`, `[EX-TX]`, `[EX-DYN]`, `[EX-DEAD]`) 및 대체안
* **완료 조건:** `docs/call_tree.md` 작성 완료 및 누락/미확인 호출 0건.

---

## 3. Wave 1: 1차 변환 — 1Lv·2Lv (02, 03 Agent 병렬 실행)
* **실행 방식:** 테이블 단위(`1Lv`) 및 프로시저 단위(`2Lv`)로 병렬 실행한다.
* **수행 절차:**
  1. **`02_core_mapper_lv1` (선행/병렬):**
     - `docs/call_tree.md`의 Main Table 기준으로 `Mapper.java`, `Mapper.xml`, 역할 기반 `DTO(*Cond/*Req/*Res)`, `1Lv(~Select/~Update)`를 생성한다.
     - 모든 메서드 ID는 `select*`, `insert*`, `update*`, `delete*`, `merge*` 접두사를 준수한다.
     - 생성된 시그니처와 DTO를 **`docs/registry.md`에 즉시 등록**한다.
  2. **`03_leaf_logic_lv2` (병렬):**
     - 내부 호출이 없는 Leaf 프로시저/함수를 `2Lv(~Procedure/~Function)`로 전환한다.
     - 반드시 `docs/registry.md`를 먼저 읽고 기존 `1Lv`를 재사용한다.
     - 필요한 쿼리가 없으면 `Mapper.xml`을 직접 수정하지 말고 **`docs/mapper_requests.md`에 요청을 남긴다.**
  3. **`02_core_mapper_lv1` (요청 처리):** `docs/mapper_requests.md`의 미처리 항목을 구현하고 `docs/registry.md`를 갱신한다.
* **품질 게이트 [Gate 1] — `06_reviewer_verifier`:**
  - `statementType="CALLABLE"` **0건** 확인
  - `2Lv`의 `Mapper` 직접 호출 및 타 `2Lv` 이상 호출 **0건** 확인
  - `docs/review_report.md`가 **`PASS`**일 때만 Wave 2로 진행한다.

---

## 4. Wave 2: 2차 구성 — 3Lv Facade (04_facade_lv3 병렬 실행)
* **실행 방식:** Call Depth 순서에 따라 도메인별로 병렬 실행한다.
* **수행 절차:**
  1. `04_facade_lv3`가 `docs/registry.md`와 완료된 `1Lv`, `2Lv`를 조합해 도메인 단위 `3Lv(~Facade)`를 구현한다.
  2. PL/SQL의 `IN/OUT` 겸용 파라미터는 Java 입력 DTO와 Return 객체로 분리한다.
  3. `AUTONOMOUS_TRANSACTION` 라벨이 있는 로직은 별도 빈의 `@Transactional(propagation = Propagation.REQUIRES_NEW)`로 분리한다.
  4. 누락된 `1Lv` 쿼리가 있으면 `docs/mapper_requests.md`에 등록한다.
* **품질 게이트 [Gate 2] — `06_reviewer_verifier`:**
  - `3Lv` 간 순환 참조 **0건** 확인 (단방향 Depth 준수)
  - 네이밍 규칙 및 `@LegacyRef` / `[EX-*]` 라벨 누락 여부 확인
  - `docs/review_report.md` **`PASS`** 시 Wave 3로 진행한다.

---

## 5. Wave 3: 3차 구성 — 4Lv Orchestrator (05_orchestrator_lv4)
* **실행 방식:** 단일 또는 소수 정예 Agent로 최종 흐름을 조율한다.
* **수행 절차:**
  1. C++ 호출 진입점 기준으로 여러 도메인의 `3Lv` 이하 계층을 조합해 `4Lv(~Orchestrator)`를 구현한다.
  2. 최종 `@Transactional` 경계와 롤백/예외 전파 정책을 선언한다.
  3. C++ 호출부와 호환되는 입출력 규격을 맞춘다.
* **품질 게이트 [Gate 3] — `06_reviewer_verifier`:**
  - `4Lv` 간 상호 호출 **0건**, 전체 계층 `CALLABLE` **0건** 최종 확인
  - 동일 입력으로 AS-IS Oracle 프로시저 vs TO-BE Java Service 결과를 비교하는 **병행 검증(Diff) 테스트** 생성 및 통과 확인.

---

## 6. 후속 고도화 (Post-Migration)
* 안정화 완료 후, 통일된 메서드 접두사(`select*` / `insert*`, `update*`, `delete*`, `merge*`)를 기준으로 단일 Mapper를 **`~ReadMapper` / `~CudMapper`**로 물리적 분리한다.
* `[EX-*]` 라벨이 기록된 구간에 대해 성능 튜닝 및 Spring Batch/집합 연산 리팩토링을 수행한다.