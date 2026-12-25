# Oracle 9i DML-Only Sample (`docs/sample/`)

실제 작업 환경과 동일하게 **아래 제약 조건**을 반영한 샘플 세트입니다.

## 1. 입력 제약 조건 (Blind Migration 시나리오)
- **제공되는 입력:**
  - Package Body (`.pkb`) 4종: `pkg_common_util.pkb`, `pkg_inventory.pkb`, `pkg_order.pkb`, `pkg_settlement.pkb`
  - Standalone Function (`.sql`) 3종: `fn_calc_vat.sql`, `fn_get_cust_grade_name.sql`, `fn_format_order_no.sql`
- **제공되지 않는 정보 (Agent 분석 시 DML에서 역추론 필요):**
  - Package Spec (`.pks`) — 프로시저/함수의 외부 공개(`PUBLIC`) 여부 미확정
  - DDL (`CREATE TABLE` / `CREATE SEQUENCE` / 제약조건 / 인덱스 / `NOT NULL`)
  - 시드 데이터 (`INSERT`)
  - C++ 호출처 명세 (외부 진입점 목록 미제공)
  - 주석 힌트 (`[EX-*]`, `1Lv~4Lv` 사전 표기 제거)

> 기존 전체 세트(DDL + 시드 + `.pks` + C++ 호출처)는 [archived/](./archived/)에 보관되어 있습니다. **전환/분석 실습 시 `archived/`를 참조하지 않고 `docs/sample/*.pkb`, `*.sql`만으로 진행한 뒤**, 완료 후 역추론 정확도를 `archived/`와 비교하는 용도로 활용하세요.

## 2. DML-Only · DDL 부재 시 Agent 주의사항

1. **`01_analyzer_labeler` (Wave 0):**
   - `SELECT / INSERT / UPDATE / DELETE` 및 `WHERE` 절 컬럼, `%TYPE` 선언, `SUBSTR`/`NVL`/`TO_CHAR` 등 DML 단서만으로 **테이블·컬럼·PK 후보·CRUD·호출 트리**를 역추론한다.
   - 확정할 수 없는 항목(정확한 컬럼 길이, `NULLABLE`, `UNIQUE`, FK, 외부 C++ 진입점 여부)은 추측하지 말고 **`확인 필요 (DDL 미제공)`**로 표시한다.
   - `.pks`와 C++ 호출처가 없으므로 타 프로시저에서 호출되지 않는 항목을 곧바로 `[EX-DEAD]`로 단정하지 말고 **`확인 필요 (외부 호출 여부 미확정)`**으로 분류한다.
2. **`02_core_mapper_lv1` (Wave 1):**
   - DDL 미제공 상태에서 추론한 DTO 필드 타입 및 `jdbcType`은 `@LegacyNote("[DDL-INFERRED] ...")`로 근거와 가정 사항을 기록한다.
   - 특히 Oracle `DATE` 컬럼(`REG_DT`, `UPD_DT` 등)은 시각 포함 여부를 알 수 없으므로 안전하게 `TIMESTAMP` 사용을 검토한다.
3. **`06_reviewer_verifier` (Gate 1~3):**
   - DDL 미제공으로 확정되지 않은 제약/길이/시퀀스 항목이 `docs/call_tree.md`와 `docs/review_report.md`에 누락 없이 추적되고 있는지 검증한다.

## 3. 샘플 구성

| 파일 | 종류 | 설명 |
| :--- | :--- | :--- |
| `fn_calc_vat.sql` | Standalone Function | 과세/면세 부가세 계산 |
| `fn_get_cust_grade_name.sql` | Standalone Function | `DECODE` 기반 등급명 변환 (`PROC_GET_ORDER_LIST` SELECT 절에서 호출) |
| `fn_format_order_no.sql` | Standalone Function | 시퀀스(`SEQ_ORDER_NO.NEXTVAL`) 기반 주문번호 생성 |
| `pkg_common_util.pkb` | Package Body | 감사 로그(`AUTONOMOUS_TRANSACTION`), 주문번호/세액 위임, 할인율 조회, 미호출 함수 |
| `pkg_inventory.pkb` | Package Body | 재고 확인, 행 잠금(`FOR UPDATE`) 증감 및 이력, 주문 취소 재고 복원, 미호출 프로시저 |
| `pkg_order.pkb` | Package Body | 라인 금액 계산, 신용한도 검증, 동적 SQL(`SYS_REFCURSOR` + `ROWNUM`), 주문 생성/취소/메인(`SAVEPOINT`) |
| `pkg_settlement.pkb` | Package Body | 일일 정산(`BULK COLLECT LIMIT 500`, `FORALL`, `SQL%BULK_ROWCOUNT`, 루프 `COMMIT`), 요약 커서, 배치 진입점 |
