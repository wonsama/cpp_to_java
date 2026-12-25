# Oracle 9i Sample PL/SQL Package Suite (`docs/sample/`)

기존 C++ 소스 및 실운영 Oracle 9i 패키지에 접근할 수 없는 상태에서 **6-Agent 전환 파이프라인(Wave 0 → Wave 3 / Gate 1~3)**을 검증·연습하기 위한 **Oracle 9i (9.2.x) 호환 샘플 패키지 세트**입니다.

## 1. 파일 구성

| 파일 | 설명 |
| :--- | :--- |
| `01_schema_ddl.sql` | 7개 테이블(`TB_CUST`, `TB_ITEM`, `TB_ORDER_MST`, `TB_ORDER_DTL`, `TB_INV_HIST`, `TB_SETTLE_MST`, `TB_AUDIT_LOG`) + 4개 시퀀스 |
| `02_seed_data.sql` | 등급별 고객, 과세/면세/부족/판매중지 상품, 시드 주문 데이터 |
| `pkg_common_util.pks` / `.pkb` | 공통 유틸, `AUTONOMOUS_TRANSACTION` 감사 로그, 시퀀스 채번, 세액/할인율 계산 |
| `pkg_inventory.pks` / `.pkb` | 재고 확인, 행 잠금(`FOR UPDATE`) 기반 재고 증감/이력, 주문 취소 시 커서 루프 재고 복원 |
| `pkg_order.pks` / `.pkb` | 주문 금액 계산, 신용한도 검증, 동적 SQL(`SYS_REFCURSOR` + `ROWNUM` 페이징), 주문 라인/취소/메인 오케스트레이션(`SAVEPOINT`) |
| `pkg_settlement.pks` / `.pkb` | 일일 정산 배치(`BULK COLLECT LIMIT 500`, `FORALL`, `SQL%BULK_ROWCOUNT`, 중간 `COMMIT`), 정산 요약 커서 |
| `cpp_call_sites.md` | 가상 C++ `CALLABLE` 호출 위치 명세 (`01_analyzer_labeler` 입력용) |

## 2. 포함된 전환 복잡도 & 예상 라벨

| 패키지.프로시저/함수 | 예상 계층 | 핵심 특징 / 예상 `[EX-*]` 라벨 |
| :--- | :--- | :--- |
| `PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG` | `2Lv` / 별도 Bean | `PRAGMA AUTONOMOUS_TRANSACTION` + `COMMIT` → **`[EX-TX]`** (`Propagation.REQUIRES_NEW` 별도 빈 분리) |
| `PKG_COMMON_UTIL.FUNC_NEXT_ORDER_NO` | `1Lv` / `2Lv` | `SEQ_ORDER_NO.NEXTVAL` 채번 → **`[EX-DBFUNC]`** (비-CALLABLE `SELECT` 래핑) |
| `PKG_COMMON_UTIL.FUNC_CALC_TAX` | `2Lv` | 순수 계산 Leaf (`~Function`) |
| `PKG_COMMON_UTIL.FUNC_GET_DISCOUNT_RATE` | `2Lv` | `WHEN NO_DATA_FOUND THEN RETURN 0` 무시 패턴 |
| `PKG_COMMON_UTIL.FUNC_UNUSED_LEGACY_PING` | 제외 | 미호출 → **`[EX-DEAD]`** |
| `PKG_INVENTORY.FUNC_CHECK_STOCK` | `2Lv` | `OUT` 파라미터(`p_shortage_qty`) + `RAISE_APPLICATION_ERROR(-20101)` |
| `PKG_INVENTORY.PROC_ADJUST_STOCK` | `3Lv` (Depth 1) | `FOR UPDATE`, `IN OUT p_after_qty`, `TB_INV_HIST` 등록, 감사 로그 호출 |
| `PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK` | `3Lv` (Depth 2) | 커서 루프 + 동일 패키지 `PROC_ADJUST_STOCK` 호출 |
| `PKG_INVENTORY.PROC_LEGACY_DUMP_STOCK` | 제외 | 미호출 → **`[EX-DEAD]`** |
| `PKG_ORDER.FUNC_CALC_LINE_AMT` | `2Lv` | `OUT` 파라미터 + 유효성 검증 |
| `PKG_ORDER.PROC_VALIDATE_ORDER_CREDIT` | `2Lv` | `IN OUT p_remain_credit`, `NO_DATA_FOUND`, `TOO_MANY_ROWS` |
| `PKG_ORDER.PROC_GET_ORDER_LIST` | `3Lv` | **`EXECUTE IMMEDIATE` 동적 SQL** + `SYS_REFCURSOR` + `ROWNUM` 페이징 → **`[EX-DYN]`** |
| `PKG_ORDER.PROC_CREATE_ORDER_ITEM` | `3Lv` (Depth 2) | `PKG_INVENTORY` + `PKG_COMMON_UTIL` 조합, `IN OUT`, `DUP_VAL_ON_INDEX` |
| `PKG_ORDER.PROC_CANCEL_ORDER` | `3Lv` (Depth 3) | `FOR UPDATE`, `PKG_INVENTORY` 재고 복원, 잔액 환급, 감사 로그 |
| `PKG_ORDER.PROC_PLACE_ORDER_MAIN` | `4Lv` (`~Orchestrator`) | C++ 진입점, `SAVEPOINT`/`ROLLBACK TO`, 파이프 구분 문자열 파싱, `VALUE_ERROR`/`INVALID_NUMBER`/`DUP_VAL_ON_INDEX`/`OTHERS` |
| `PKG_SETTLEMENT.PROC_AGG_CUST_DAILY` | `3Lv` / Batch | **`BULK COLLECT LIMIT 500` + `FORALL` + 루프 내 `COMMIT`** → **`[EX-PERF] [EX-TX]`** |
| `PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY` | `3Lv` | `DECODE`, `NVL`, `SYS_REFCURSOR` 집계 |
| `PKG_SETTLEMENT.PROC_RUN_DAILY_SETTLE_BATCH` | `4Lv` (`~Orchestrator`) | C++ 배치 진입점 |

## 3. Oracle 9i 호환성 원칙
- **미사용 (10g+ / 11g+ / 12c+):** `IDENTITY`, `REGEXP_*`, `LISTAGG`, `FETCH FIRST` / `OFFSET ... FETCH`, `CONTINUE`, `SIMPLE_INTEGER`, `MERGE ... DELETE`
- **사용 (9i 표준):** `SEQUENCE.NEXTVAL`, `SYS_REFCURSOR`, `ROWNUM` 페이징, `NVL`/`DECODE`, `INSTR`/`SUBSTR`, `SAVEPOINT`/`ROLLBACK TO`, `PRAGMA AUTONOMOUS_TRANSACTION`, `BULK COLLECT LIMIT`/`FORALL`/`SQL%BULK_ROWCOUNT`

## 4. 로컬 Docker Oracle 적재 방법

```bash
# 1) DDL + 시드 데이터 + 4개 패키지 컴파일 (FREEPDB1 / WONSAMA 스키마)
for f in 01_schema_ddl.sql 02_seed_data.sql \
         pkg_common_util.pks pkg_common_util.pkb \
         pkg_inventory.pks pkg_inventory.pkb \
         pkg_order.pks pkg_order.pkb \
         pkg_settlement.pks pkg_settlement.pkb; do
  (echo "SET DEFINE OFF"; cat "docs/sample/$f") | \
    docker exec -i oracle-local-db sqlplus -s wonsama/<APP_PASSWORD>@FREEPDB1
done

# 2) 컴파일 오류 0건 확인
docker exec -i oracle-local-db sqlplus -s wonsama/<APP_PASSWORD>@FREEPDB1 <<< "SELECT NAME, TYPE, LINE, TEXT FROM USER_ERRORS ORDER BY NAME, SEQUENCE;"
```
