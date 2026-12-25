# Call Tree & Labeling Baseline (`state/call_tree.md`)

- **담당 Agent:** `01_analyzer_labeler`
- **분석 모드:** **DML-Only Blind Mode** (DDL / `.pks` / 시드 / C++ 호출처 미제공, `.pkb` 4종 + standalone `.sql` 3종만 분석 — `docs/sample/archived/` 미접근)
- **상태:** `DONE (WITH ESCALATIONS — DML-Only)` *(내부 호출 관계 미확인 0건 / DDL·`.pks`·외부 호출 여부 에스컬레이션 18건)*
- **최종 갱신:** `2026-12-25 23:10:56` *(KST 기준 — `phase0_analyze` `RERUN` 증분 검증: 신규 0 / 변경 0 / 유지 7 / 미존재 0)*

> **주의 (DML-Only 모드 제약):** `.pks`, DDL, C++ 호출처가 제공되지 않았으므로, 타 프로시저에서 호출되지 않는 7개 항목(in-degree=0)을 `[EX-DEAD]`로 단정하지 않고 **`확인 필요 (외부 호출 여부 미확정)`**로 기록했습니다. 테이블·컬럼·타입·PK/FK/시퀀스 제약은 DML 단서 기반 역추론 결과이며, 미확정 사항은 **`확인 필요 (DDL 미제공)`**으로 분리 추적합니다.

---

## 1. 분석 대상 요약

| 항목 | 건수 | 비고 |
| :--- | ---: | :--- |
| 총 분석 소스 파일 | 7 | `.sql` 3종(`fn_calc_vat`, `fn_get_cust_grade_name`, `fn_format_order_no`) + `.pkb` 4종(`pkg_common_util`, `pkg_inventory`, `pkg_order`, `pkg_settlement`) |
| 총 대상 프로시저/함수 | 21 | Standalone Function 3 + `PKG_COMMON_UTIL` 5 + `PKG_INVENTORY` 4 + `PKG_ORDER` 6 + `PKG_SETTLEMENT` 3 |
| 내부 호출 엣지 (Unique) | 19 | **순환 호출 0건** (`PASS`) |
| `1Lv` (`~Select`/`~Update`) | 1 | `PROC_LEGACY_DUMP_STOCK` (단일 테이블 `COUNT(1)`, 전환 보류 후보) *(참고: Wave 1에서 테이블 기준 `1Lv` 7쌍 별도 생성)* |
| `2Lv` (`~Procedure`/`~Function`) | 10 | Leaf 로직 (D=0) |
| `3Lv` (`~Facade`) | 7 | 하위 `1Lv`/`2Lv`/하위 Depth `3Lv` 조합 (D=1~2) |
| `4Lv` (`~Orchestrator`) | 3 | 다중 도메인 조율 진입점 후보 (D=2~3) |
| `[EX-*]` 보유 대상 수 | 8 | 태그 총 12건 (`[EX-PERF]` 1, `[EX-DBFUNC]` 7, `[EX-TX]` 3, `[EX-DYN]` 1) |
| `[EX-DEAD]` 확정 | 0 | **후보 2건** (`FUNC_UNUSED_LEGACY_PING`, `PROC_LEGACY_DUMP_STOCK`) — `.pks` + C++ 호출처 확인 전 확정 금지 |
| `확인 필요` 에스컬레이션 | 18 | DDL 미제공 9건 + 외부 호출 여부 미확정 7건 + `.pks` 가시성 1건 + 입력/임계치 계약 1건 |
| 역추론 테이블 / 시퀀스 | 7 / 4 | `TB_AUDIT_LOG`, `TB_CUST`, `TB_ITEM`, `TB_INV_HIST`, `TB_ORDER_MST`, `TB_ORDER_DTL`, `TB_SETTLE_MST` / `SEQ_ORDER_NO`, `SEQ_AUDIT_LOG`, `SEQ_INV_HIST`, `SEQ_SETTLE_NO` |

---

## 2. Call Tree 상세 테이블

| ID | AS-IS 패키지 | 프로시저/함수 | 원본 파일:라인 | C++ 호출 위치 | 목표 계층 | Call Depth | 하위 호출 대상 | 상위 호출 대상 (Caller) | 순환 호출(Y/N) | Main Table | CRUD | 커서/루프 | 동적 SQL | COMMIT/ROLLBACK | AUTONOMOUS_TX | IN/OUT/IN OUT | REF CURSOR | 예외 라벨 (`[EX-*]`) | 대체안 메모 | 전환 상태 |
| :--- | :--- | :--- | :--- | :--- | :--- | ---: | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| CT-001 | `(STANDALONE)` | `FN_CALC_VAT` | `docs/sample/fn_calc_vat.sql:1-18` | 내부 위임 (`FUNC_CALC_TAX`) | `2Lv` (`~Function`) | 0 | 없음 | `PKG_COMMON_UTIL.FUNC_CALC_TAX` (`pkg_common_util.pkb:53`) | N | 없음 (순수 연산) | - | N | N | N | N | 2/0/0 *(RET: NUMBER)* | N | - | Java `BigDecimal` 기반 부가세 계산(`ROUND(..., 0)`, `HALF_UP` 확인) | 분석 |
| CT-002 | `(STANDALONE)` | `FN_GET_CUST_GRADE_NAME` | `docs/sample/fn_get_cust_grade_name.sql:1-16` | 내부 SQL 호출 | `2Lv` (`~Function`) | 0 | 없음 | `PKG_ORDER.PROC_GET_ORDER_LIST` (`pkg_order.pkb:130`, 동적 SELECT 절) | N | `DUAL` (`DECODE`) | - | N | N | N | N | 1/0/0 *(RET: VARCHAR2)* | N | `[EX-DBFUNC]` | SQL 내부 `DECODE`/`CASE` 인라인 변환 또는 Java `2Lv` 등급명 매핑 유틸로 이관 (`CALLABLE` 금지) | 분석 |
| CT-003 | `(STANDALONE)` | `FN_FORMAT_ORDER_NO` | `docs/sample/fn_format_order_no.sql:1-18` | 내부 위임 (`FUNC_NEXT_ORDER_NO`) | `2Lv` (`~Function`) | 0 | 없음 *(시퀀스 직접 참조)* | `PKG_COMMON_UTIL.FUNC_NEXT_ORDER_NO` (`pkg_common_util.pkb:45`) | N | `DUAL` (`SEQ_ORDER_NO.NEXTVAL`) | R | N | N | N | N | 1/0/0 *(RET: VARCHAR2)* | N | `[EX-DBFUNC]` | `1Lv` 비-CALLABLE `selectOneNextOrderNo` 래핑 후 Java에서 `'ORD' + yyyyMMdd + LPAD(6,'0')` 포맷팅 | 분석 |
| CT-004 | `PKG_COMMON_UTIL` | `PROC_WRITE_AUDIT_LOG` | `docs/sample/pkg_common_util.pkb:3-39` | 확인 필요 (외부 직접 호출 여부) | `2Lv` (`~Procedure`) | 0 | 없음 *(시퀀스 직접 참조)* | `PROC_ADJUST_STOCK` (`:77,:105`), `PROC_CANCEL_ORDER` (`:245`), `PROC_PLACE_ORDER_MAIN` (`:379,:389,:394,:399,:404`), `PROC_AGG_CUST_DAILY` (`:81`), `PROC_RUN_DAILY_SETTLE_BATCH` (`:138,:146,:155`) | N | `TB_AUDIT_LOG` *(+ `SEQ_AUDIT_LOG`)* | C | N | N | Y (`COMMIT :35`, `ROLLBACK :38`) | Y (`PRAGMA :11`) | 6/0/0 | N | `[EX-TX] [EX-DBFUNC]` | 별도 Spring Bean + `@Transactional(propagation = Propagation.REQUIRES_NEW)` 분리(self-invocation 금지), `1Lv` `AuditLogUpdate` + `selectOneNextAuditLogId` 호출. 예외 발생 시 내부 삼킴(`WHEN OTHERS`) 동등성 유지 | 분석 |
| CT-005 | `PKG_COMMON_UTIL` | `FUNC_NEXT_ORDER_NO` | `docs/sample/pkg_common_util.pkb:41-46` | 확인 필요 (외부 직접 호출 여부) | `3Lv` (`~Facade`) | 1 | `FN_FORMAT_ORDER_NO` (`:45`) | `PKG_ORDER.PROC_PLACE_ORDER_MAIN` (`pkg_order.pkb:304`) | N | 없음 (위임) | R *(간접)* | N | N | N | N | 1/0/0 *(RET: VARCHAR2)* | N | `[EX-DBFUNC]` | `2Lv` 호출 위임 래퍼(2Lv간 호출 금지 규칙으로 `3Lv` 분류). `FN_FORMAT_ORDER_NO` 기반 주문번호 채번 Facade | 분석 |
| CT-006 | `PKG_COMMON_UTIL` | `FUNC_CALC_TAX` | `docs/sample/pkg_common_util.pkb:48-54` | 확인 필요 (외부 직접 호출 여부) | `3Lv` (`~Facade`) | 1 | `FN_CALC_VAT` (`:53`) | `PKG_ORDER.PROC_CREATE_ORDER_ITEM` (`pkg_order.pkb:179`) | N | 없음 (위임) | - | N | N | N | N | 2/0/0 *(RET: NUMBER)* | N | - | `2Lv` `FN_CALC_VAT` 위임 Facade (2Lv간 호출 금지 규칙으로 `3Lv` 분류) | 분석 |
| CT-007 | `PKG_COMMON_UTIL` | `FUNC_GET_DISCOUNT_RATE` | `docs/sample/pkg_common_util.pkb:56-81` | 확인 필요 (외부 직접 호출 여부) | `2Lv` (`~Function`) | 0 | 없음 | `PKG_ORDER.PROC_PLACE_ORDER_MAIN` (`pkg_order.pkb:300`) | N | `TB_CUST` | R | N | N | N | N | 1/0/0 *(RET: NUMBER)* | N | - | `1Lv` `CustSelect` 조회 후 등급별 할인율 분기 (`NO_DATA_FOUND → 0.0000`) | 분석 |
| CT-008 | `PKG_COMMON_UTIL` | `FUNC_UNUSED_LEGACY_PING` | `docs/sample/pkg_common_util.pkb:83-86` | 확인 필요 (외부 호출 여부 미확정) | `2Lv` (`~Function`) *(보류 후보)* | 0 | 없음 | 없음 (내부 미호출) | N | 없음 | - | N | N | N | N | 0/0/0 *(RET: VARCHAR2)* | N | `확인 필요 (외부 호출 여부 미확정)` | **`[EX-DEAD]` 후보** — `'LEGACY_PONG_9I'` 고정 반환. `.pks` 공개 여부 및 C++ 호출 부재 확인 후 `[EX-DEAD]`/드롭 확정 | 확인 필요 |
| CT-009 | `PKG_INVENTORY` | `FUNC_CHECK_STOCK` | `docs/sample/pkg_inventory.pkb:3-37` | 확인 필요 (외부 직접 호출 여부) | `2Lv` (`~Function`) | 0 | 없음 | `PKG_ORDER.PROC_CREATE_ORDER_ITEM` (`pkg_order.pkb:164`) | N | `TB_ITEM` | R | N | N | N | N | 2/1/0 *(RET: CHAR)* | N | - | `1Lv` `ItemSelect` 조회 + 판매여부/부족수량 계산. `OUT p_shortage_qty` + 반환값은 `*Res` DTO로 분리. `-20101`/`-20102` → `OraApplicationException` | 분석 |
| CT-010 | `PKG_INVENTORY` | `PROC_ADJUST_STOCK` | `docs/sample/pkg_inventory.pkb:39-114` | 확인 필요 (외부 직접 호출 여부) | `3Lv` (`~Facade`) | 1 | `PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG` (`:77,:105`) | `PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK` (`:133`), `PKG_ORDER.PROC_CREATE_ORDER_ITEM` (`pkg_order.pkb:191`) | N | `TB_ITEM`, `TB_INV_HIST` *(+ `SEQ_INV_HIST`)* | R/U/C | N | N | N | N | 5/0/1 | N | `[EX-DBFUNC]` | `TB_ITEM` 행 잠금(`FOR UPDATE`, `1Lv` `ItemSelect`) 유지 + `ItemUpdate` + `selectOneNextInvHistId` + `InvHistUpdate`. 부족/안전재고 WARN 로그는 별도 `REQUIRES_NEW` Bean 호출(`-20105` 롤백 시에도 로그 보존). `IN OUT p_after_qty`는 반환 `*Res`로 분리 | 분석 |
| CT-011 | `PKG_INVENTORY` | `PROC_RELEASE_ORDER_STOCK` | `docs/sample/pkg_inventory.pkb:116-149` | 확인 필요 (외부 직접 호출 여부) | `3Lv` (`~Facade`) | 2 | `PKG_INVENTORY.PROC_ADJUST_STOCK` (`:133`) | `PKG_ORDER.PROC_CANCEL_ORDER` (`pkg_order.pkb:227`) | N | `TB_ORDER_DTL` | R/U | Y (`CURSOR c_lines` + `FOR LOOP`) | N | N | N | 1/1/0 | N | - | `1Lv` `OrderDtlSelect`로 `'ACTIVE'` 라인 목록 조회 후 루프 내 `PROC_ADJUST_STOCK` (`D=1`) 및 `OrderDtlUpdate`(`'CANCELLED'`). 주문당 최대 라인 수 확인 필요(대용량 시 `[EX-PERF]` 검토) | 분석 |
| CT-012 | `PKG_INVENTORY` | `PROC_LEGACY_DUMP_STOCK` | `docs/sample/pkg_inventory.pkb:151-155` | 확인 필요 (외부 호출 여부 미확정) | `1Lv` (`~Select`) *(보류 후보)* | 0 | 없음 | 없음 (내부 미호출) | N | `TB_ITEM` | R | N | N | N | N | 0/0/0 | N | `확인 필요 (외부 호출 여부 미확정)` | **`[EX-DEAD]` 후보** — `SELECT COUNT(1) INTO v_dummy` 무동작 조회. `.pks` 공개 여부 및 C++ 호출 부재 확인 후 `[EX-DEAD]`/드롭 확정 | 확인 필요 |
| CT-013 | `PKG_ORDER` | `FUNC_CALC_LINE_AMT` | `docs/sample/pkg_order.pkb:3-25` | 확인 필요 (외부 직접 호출 여부) | `2Lv` (`~Function`) | 0 | 없음 | `PKG_ORDER.PROC_CREATE_ORDER_ITEM` (`pkg_order.pkb:177`) | N | 없음 (순수 연산) | - | N | N | N | N | 3/1/0 *(RET: NUMBER)* | N | - | Java `BigDecimal` 기반 라인 총액/할인액 계산(`-20203`/`-20204` → `OraApplicationException`). `OUT p_disc_amt` + 반환값은 `*Res` DTO로 분리 | 분석 |
| CT-014 | `PKG_ORDER` | `PROC_VALIDATE_ORDER_CREDIT` | `docs/sample/pkg_order.pkb:27-58` | 확인 필요 (외부 직접 호출 여부) | `2Lv` (`~Procedure`) | 0 | 없음 | `PKG_ORDER.PROC_PLACE_ORDER_MAIN` (`pkg_order.pkb:301,:361`) | N | `TB_CUST` | R | N | N | N | N | 2/0/1 | N | - | `1Lv` `CustSelect` 조회 + 여신 상태/한도 검증(`-20200`/`-20201`/`-20202`/`-20299` → `OraApplicationException`). `IN OUT p_remain_credit`은 반환 `*Res`로 분리 | 분석 |
| CT-015 | `PKG_ORDER` | `PROC_GET_ORDER_LIST` | `docs/sample/pkg_order.pkb:60-144` | 확인 필요 (외부 호출 여부 미확정 — C++ 조회 진입점 유력) | `3Lv` (`~Facade`) | 1 | `FN_GET_CUST_GRADE_NAME` (`:130`, 동적 SELECT 절) | 없음 (내부 미호출) | N | `TB_ORDER_MST`, `TB_CUST` | R | N | Y (`EXECUTE IMMEDIATE :119`, `OPEN FOR :142`) | N | N | 7/2/0 | Y (`p_result_cur`) | `[EX-DYN] [EX-DBFUNC]` | 동적 SQL → MyBatis `<where>`/`<if>` 정적화 전환(`${}` 금지, `#{}` + `jdbcType` 필수). Oracle 9i `ROWNUM` 2중 서브쿼리 페이징 유지(`FETCH FIRST`/`OFFSET` 금지). `SYS_REFCURSOR` → `List<*Res>` + `totalCnt` 반환 DTO 분리. `FN_GET_CUST_GRADE_NAME`은 `DECODE`/`CASE` 인라인 또는 Java 매핑 | 확인 필요 |
| CT-016 | `PKG_ORDER` | `PROC_CREATE_ORDER_ITEM` | `docs/sample/pkg_order.pkb:146-202` | 확인 필요 (외부 직접 호출 여부) | `3Lv` (`~Facade`) | 2 | `PKG_INVENTORY.FUNC_CHECK_STOCK` (`:164`), `PKG_ORDER.FUNC_CALC_LINE_AMT` (`:177`), `PKG_COMMON_UTIL.FUNC_CALC_TAX` (`:179`), `PKG_INVENTORY.PROC_ADJUST_STOCK` (`:191`) | `PKG_ORDER.PROC_PLACE_ORDER_MAIN` (`pkg_order.pkb:338`) | N | `TB_ITEM`, `TB_ORDER_DTL` | R/C | N | N | N | N | 5/3/1 | N | - | 재고확인→단가조회(`ItemSelect`)→금액/세액계산→`OrderDtlUpdate`(INSERT)→재고차감(`PROC_ADJUST_STOCK`). `DUP_VAL_ON_INDEX` → `-20211` `OraApplicationException`. `OUT`/`IN OUT` 4개 필드는 `*Res` DTO로 분리 | 분석 |
| CT-017 | `PKG_ORDER` | `PROC_CANCEL_ORDER` | `docs/sample/pkg_order.pkb:204-253` | 확인 필요 (외부 호출 여부 미확정 — C++ 진입점 유력) | `4Lv` (`~Orchestrator`) | 3 | `PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK` (`:227`), `PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG` (`:245`) | 없음 (내부 미호출) | N | `TB_ORDER_MST`, `TB_CUST` | R/U | N | N | N | N | 2/2/0 | N | - | `@Transactional` 진입점. `TB_ORDER_MST` `FOR UPDATE` 잠금(`1Lv` `OrderMstSelect`) → 재고 복원(`PROC_RELEASE_ORDER_STOCK`) → 주문 `'CANCELLED'` & `MEMO` 갱신 → `TB_CUST.BALANCE_AMT` 차감(0 하한) → 감사 로그(`REQUIRES_NEW`). `-20220`/`-20221` 매핑 | 확인 필요 |
| CT-018 | `PKG_ORDER` | `PROC_PLACE_ORDER_MAIN` | `docs/sample/pkg_order.pkb:255-405` | 확인 필요 (외부 호출 여부 미확정 — C++ 메인 진입점 유력) | `4Lv` (`~Orchestrator`) | 3 | `PKG_COMMON_UTIL.FUNC_GET_DISCOUNT_RATE` (`:300`), `PKG_ORDER.PROC_VALIDATE_ORDER_CREDIT` (`:301,:361`), `PKG_COMMON_UTIL.FUNC_NEXT_ORDER_NO` (`:304`), `PKG_ORDER.PROC_CREATE_ORDER_ITEM` (`:338`), `PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG` (`:379,:389,:394,:399,:404`) | 없음 (내부 미호출) | N | `TB_ORDER_MST`, `TB_CUST` | C/U | Y (`WHILE` 문자열 파싱 루프) | N | Y (`SAVEPOINT :298`, `ROLLBACK TO :386,:391,:396,:401`) | N | 4/3/1 | N | `[EX-TX]` | `@Transactional` 진입점. `SAVEPOINT` 부분 롤백 → Spring 트랜잭션 경계/롤백으로 대체하고 `ERROR` 감사 로그는 별도 `REQUIRES_NEW` Bean 호출. `VALUE_ERROR`/`INVALID_NUMBER`/`DUP_VAL_ON_INDEX`/`OTHERS` 예외 매핑 및 `p_err_code`/`p_err_msg` 반환 계약 확인 필요. `p_items_spec`(`item:qty\|...`) 파싱은 Java 유틸로 분리 | 확인 필요 |
| CT-019 | `PKG_SETTLEMENT` | `PROC_AGG_CUST_DAILY` | `docs/sample/pkg_settlement.pkb:3-93` | 확인 필요 (외부 직접 호출 여부) | `3Lv` (`~Facade`) | 1 | `PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG` (`:81`) | `PKG_SETTLEMENT.PROC_RUN_DAILY_SETTLE_BATCH` (`pkg_settlement.pkb:144`) | N | `TB_ORDER_MST`, `TB_SETTLE_MST` *(+ `SEQ_SETTLE_NO`)* | R/C/U | Y (`CURSOR` + `BULK COLLECT LIMIT 500` + `FORALL` + `FOR LOOP`) | N | Y (루프 내 `COMMIT :77`, `ROLLBACK :91`) | N | 1/2/0 | N | `[EX-PERF] [EX-TX] [EX-DBFUNC]` | `BULK COLLECT/FORALL/SQL%BULK_ROWCOUNT` upsert → Oracle 9i `MERGE`(양쪽 절 필수, `DELETE WHERE` 금지) 또는 `ExecutorType.BATCH`/Spring Batch 청크 처리. 루프 내 `COMMIT`은 청크별 `REQUIRES_NEW` 트랜잭션 Bean으로 분리. `SEQ_SETTLE_NO.NEXTVAL`은 비-CALLABLE `selectOneNextSettleNo` 래핑 | 분석 |
| CT-020 | `PKG_SETTLEMENT` | `PROC_GET_SETTLE_SUMMARY` | `docs/sample/pkg_settlement.pkb:95-116` | 확인 필요 (외부 호출 여부 미확정 — C++ 조회 진입점 유력) | `2Lv` (`~Procedure`) | 0 | 없음 | 없음 (내부 미호출) | N | `TB_SETTLE_MST`, `TB_CUST` | R | N | N | N | N | 2/1/0 | Y (`p_result_cur`) | - | `1Lv` `SettleMstSelect` 집계 조인 쿼리(`DECODE` VIP 합계, Oracle 9i 호환) 호출 후 `List<*Res>` 반환 (`SYS_REFCURSOR` 제거) | 확인 필요 |
| CT-021 | `PKG_SETTLEMENT` | `PROC_RUN_DAILY_SETTLE_BATCH` | `docs/sample/pkg_settlement.pkb:118-160` | 확인 필요 (외부 호출 여부 미확정 — C++/배치 진입점 유력) | `4Lv` (`~Orchestrator`) | 2 | `PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG` (`:138,:146,:155`), `PKG_SETTLEMENT.PROC_AGG_CUST_DAILY` (`:144`) | 없음 (내부 미호출) | N | 없음 (위임) | R/C/U *(간접)* | N | N | N | N | 1/4/0 | N | - | 배치 진입점. `PROC_AGG_CUST_DAILY`가 청크 단위 커밋(`REQUIRES_NEW`)을 수행하므로, `4Lv` 전체를 단일 거대 `@Transactional`로 감싸지 않도록 경계 주의(동등성 유지). 시작/종료/오류 감사 로그 분리 호출 | 확인 필요 |

> **참고 (AS-IS 라인 확인 기준):** 모든 라인 번호는 원본 파일(`docs/sample/*.sql`, `*.pkb`)의 1-based 기준이며, `전환 상태`가 `확인 필요`인 7건은 모두 내부 caller가 없는(`in-degree = 0`) 항목입니다.

---

## 3. Call Graph 시각화 및 순환 호출 검증

```mermaid
flowchart LR
    subgraph L4["4Lv Orchestrator"]
        POM["PKG_ORDER.PROC_PLACE_ORDER_MAIN (D=3)"]
        CAN["PKG_ORDER.PROC_CANCEL_ORDER (D=3)"]
        BAT["PKG_SETTLEMENT.PROC_RUN_DAILY_SETTLE_BATCH (D=2)"]
    end

    subgraph L3["3Lv Facade"]
        COI["PKG_ORDER.PROC_CREATE_ORDER_ITEM (D=2)"]
        GOL["PKG_ORDER.PROC_GET_ORDER_LIST (D=1)"]
        ROS["PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK (D=2)"]
        ADJ["PKG_INVENTORY.PROC_ADJUST_STOCK (D=1)"]
        AGG["PKG_SETTLEMENT.PROC_AGG_CUST_DAILY (D=1)"]
        NNO["PKG_COMMON_UTIL.FUNC_NEXT_ORDER_NO (D=1)"]
        CTX["PKG_COMMON_UTIL.FUNC_CALC_TAX (D=1)"]
    end

    subgraph L2["2Lv Leaf Function / Procedure"]
        WAL["PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG (D=0)"]
        GDR["PKG_COMMON_UTIL.FUNC_GET_DISCOUNT_RATE (D=0)"]
        FON["FN_FORMAT_ORDER_NO (D=0)"]
        CVT["FN_CALC_VAT (D=0)"]
        CGN["FN_GET_CUST_GRADE_NAME (D=0)"]
        CHK["PKG_INVENTORY.FUNC_CHECK_STOCK (D=0)"]
        CLA["PKG_ORDER.FUNC_CALC_LINE_AMT (D=0)"]
        VOC["PKG_ORDER.PROC_VALIDATE_ORDER_CREDIT (D=0)"]
        GSS["PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY (D=0)"]
        PING["PKG_COMMON_UTIL.FUNC_UNUSED_LEGACY_PING (D=0)?"]
    end

    subgraph L1["1Lv Candidate"]
        DUMP["PKG_INVENTORY.PROC_LEGACY_DUMP_STOCK (D=0)?"]
    end

    POM --> GDR
    POM --> VOC
    POM --> NNO
    POM --> COI
    POM --> WAL

    CAN --> ROS
    CAN --> WAL

    BAT --> AGG
    BAT --> WAL

    COI --> CHK
    COI --> CLA
    COI --> CTX
    COI --> ADJ

    GOL --> CGN

    ROS --> ADJ
    ADJ --> WAL

    AGG --> WAL

    NNO --> FON
    CTX --> CVT
```

- **순환 호출 검증 결과:** 위상 정렬(DFS 3-color cycle detection) 수행 완료 → **순환 참조 0건 (`PASS`)**
- **동일 Depth `3Lv → 3Lv` 호출 검증:**
  - `PROC_CREATE_ORDER_ITEM (D=2)` → `FUNC_CALC_TAX (D=1)` (`PASS`)
  - `PROC_CREATE_ORDER_ITEM (D=2)` → `PROC_ADJUST_STOCK (D=1)` (`PASS`)
  - `PROC_RELEASE_ORDER_STOCK (D=2)` → `PROC_ADJUST_STOCK (D=1)` (`PASS`)
- **단방향 위반:** **0건 (`PASS`)**

---

## 4. `3Lv` 도메인 의존성 계층 제안 (`AGENTS.md` 7.3.4절 기준)

호출 그래프의 도메인 간 교차 호출(Cross-domain unique edges) 집계 결과입니다.

| 순위 (계층) | 도메인 (AS-IS 패키지) | 교차 도메인 Fan-in | 교차 도메인 Fan-out | 의존 대상 도메인 | 설명 |
| :---: | :--- | ---: | ---: | :--- | :--- |
| **1 (기반)** | **`Common`** (`FN_*`, `PKG_COMMON_UTIL`) | **9** | **0** | 없음 | 감사 로그, 주문번호 채번, 부가세/등급명, 고객 할인율 등 전 도메인 공통 참조 최상위 |
| **2 (Core)** | **`Inventory`** (`PKG_INVENTORY`) | **3** | **1** | `Common` | 재고 확인/조정/복원 핵심 도메인 (`Order`가 호출) |
| **3 (Process)** | **`Order`** (`PKG_ORDER`) | **0** | **9** | `Common`, `Inventory` | 주문 생성/취소/조회 프로세스 (`Common`·`Inventory` 조합) |
| **3 (Settlement)** | **`Settlement`** (`PKG_SETTLEMENT`) | **0** | **2** | `Common` *(+ `TB_ORDER_MST` `1Lv` 조회)* | 일일 정산 집계/요약/배치 (`PKG_ORDER` 프로시저 호출 없음, `OrderMstSelect`만 참조) |

- **교차 도메인 상세 엣지:** `Inventory → Common` (1건), `Order → Common` (6건), `Order → Inventory` (3건), `Settlement → Common` (2건)
- **권고:** `Common ← Inventory ← Order` 및 `Common ← Settlement` 단방향 의존 계층으로 확정 가능 (Wave 2에서 `Common → Inventory → Order / Settlement` 순서로 `3Lv` 병렬 전환 권장).

---

## 5. 예외 라벨 요약 (`[EX-*]`)

| 라벨 코드 | 건수 (대상 기준) | 해당 AS-IS (`PKG.PROC`) | 사유 | 권장 대체안 |
| :--- | ---: | :--- | :--- | :--- |
| **`[EX-PERF]`** | 1 | `PKG_SETTLEMENT.PROC_AGG_CUST_DAILY` | `BULK COLLECT LIMIT 500`, `FORALL`, `SQL%BULK_ROWCOUNT` 대량 upsert | Oracle 9i `MERGE` *(양쪽 절 필수, `DELETE WHERE` 금지)* 또는 `ExecutorType.BATCH` / Spring Batch 청크 처리 |
| **`[EX-DBFUNC]`** | 7 | `FN_GET_CUST_GRADE_NAME`, `FN_FORMAT_ORDER_NO`, `PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG`, `PKG_COMMON_UTIL.FUNC_NEXT_ORDER_NO`, `PKG_INVENTORY.PROC_ADJUST_STOCK`, `PKG_ORDER.PROC_GET_ORDER_LIST`, `PKG_SETTLEMENT.PROC_AGG_CUST_DAILY` | 시퀀스 4종(`SEQ_ORDER_NO`, `SEQ_AUDIT_LOG`, `SEQ_INV_HIST`, `SEQ_SETTLE_NO`) `.NEXTVAL` 및 SQL 내부 호출 DB 함수(`FN_GET_CUST_GRADE_NAME`) | 시퀀스는 `1Lv` 비-CALLABLE `selectOneNext*` 래핑, `FN_GET_CUST_GRADE_NAME`은 `DECODE`/`CASE` 인라인 또는 Java `2Lv` 매핑 |
| **`[EX-TX]`** | 3 | `PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG`, `PKG_ORDER.PROC_PLACE_ORDER_MAIN`, `PKG_SETTLEMENT.PROC_AGG_CUST_DAILY` | `PRAGMA AUTONOMOUS_TRANSACTION` + 내부 `COMMIT/ROLLBACK`, `SAVEPOINT`/`ROLLBACK TO`, 루프 내 청크 `COMMIT` | 감사 로그·청크 커밋은 **별도 Spring Bean `@Transactional(propagation = Propagation.REQUIRES_NEW)`** 분리(self-invocation 금지); `SAVEPOINT`는 Spring 트랜잭션 롤백 경계로 재설계 |
| **`[EX-DYN]`** | 1 | `PKG_ORDER.PROC_GET_ORDER_LIST` | `EXECUTE IMMEDIATE` + `OPEN p_result_cur FOR` 동적 WHERE 조립 (`(:bN IS NULL OR 1 = 1)` 포함) | MyBatis `<where>`, `<if>` 정적 태그 전환 (`${}` 금지, `#{}` + `jdbcType` 필수) + Oracle 9i `ROWNUM` 페이징 유지 |
| **`[EX-DEAD]`** | 0 *(후보 2)* | *(후보: `PKG_COMMON_UTIL.FUNC_UNUSED_LEGACY_PING`, `PKG_INVENTORY.PROC_LEGACY_DUMP_STOCK`)* | 내부 호출처 0건이나 `.pks`/C++ 호출처 미제공으로 확정 보류 | `.pks` + C++ 호출처 검증 후 `[EX-DEAD]` 확정 또는 전환 대상 편입 |

> **교차 검증 메모:** `PROC_GET_ORDER_LIST`, `PROC_PLACE_ORDER_MAIN`, `PROC_AGG_CUST_DAILY` 등 복수 사유 대상은 모두 공백 구분으로 중복 기입되었으며, Wave 1~3 구현 시 해당 Java/XML 소스의 `@LegacyNote`와 1:1 대조 대상입니다.

---

## 6. 역추론 스키마 요약 (DML-Only 추론 — DDL 미제공)

### 6.1 테이블 역추론 (7개)

| 테이블 | 추정 도메인 | 추론 컬럼 (추론 타입 / 근거) | PK/UK 후보 | FK 후보 | CRUD 관측 | 미확정 사항 (`확인 필요`) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`TB_AUDIT_LOG`** | `Common` | `LOG_ID` (`NUMBER`, `SEQ_AUDIT_LOG`), `PKG_NAME` (`VARCHAR2(50)` `SUBSTR`), `PROC_NAME` (`VARCHAR2(80)` `SUBSTR`), `LOG_LEVEL` (`VARCHAR2(10)` `'INFO'\|'WARN'\|'ERROR'`), `ERR_CODE` (`NUMBER`), `REF_KEY` (`VARCHAR2(50)` `SUBSTR`), `LOG_MSG` (`VARCHAR2(1000)` `SUBSTR`), `REG_DT` (`DATE`/`SYSDATE`, `TIMESTAMP` 권장) | `LOG_ID` (PK) | - | C | 정확한 길이, `NULLABLE`, 추가 컬럼, 인덱스 `확인 필요 (DDL 미제공)` |
| **`TB_CUST`** | `Common`/`Order` *(기준정보)* | `CUST_ID` (`VARCHAR2(20)` `pkg_order:210`), `CUST_NAME` (`VARCHAR2(?)`), `CUST_GRADE` (`VARCHAR2(10)` `'VIP'\|'GOLD'\|'SILVER'\|'BRONZE'`), `CUST_STATUS` (`VARCHAR2(10)` `'ACTIVE'`), `CREDIT_LIMIT` (`NUMBER(15,2)`), `BALANCE_AMT` (`NUMBER(15,2)`), `UPD_DT` (`DATE`/`SYSDATE`, `TIMESTAMP` 권장) | `CUST_ID` (PK — `TOO_MANY_ROWS` 예외 근거) | - | R/U | `CUST_NAME` 길이, `REG_DT` 유무, `NULLABLE`/DEFAULT/CHECK 제약 `확인 필요 (DDL 미제공)` |
| **`TB_ITEM`** | `Inventory` | `ITEM_CD` (`VARCHAR2(20)` `pkg_order:271`), `STOCK_QTY` (`NUMBER(12,0)`), `SALE_YN` (`CHAR(1)` `'Y'\|'N'`), `SAFE_STOCK_QTY` (`NUMBER(12,0)`), `UNIT_PRICE` (`NUMBER(15,2)`), `TAX_TYPE` (`CHAR(1)` `'E'\|'T'`), `UPD_DT` (`DATE`/`SYSDATE`, `TIMESTAMP` 권장) | `ITEM_CD` (PK) | - | R/U | 정확한 길이, `ITEM_NAME` 등 미참조 컬럼, `CHECK`/`NULLABLE`/`REG_DT` 유무 `확인 필요 (DDL 미제공)` |
| **`TB_INV_HIST`** | `Inventory` | `HIST_ID` (`NUMBER`, `SEQ_INV_HIST`), `ITEM_CD` (`VARCHAR2(20)?`), `ORDER_NO` (`VARCHAR2(20)?`), `MOVE_TYPE` (`VARCHAR2(10)` `'IN'\|'OUT'\|'RESERVE'\|'RELEASE'`), `MOVE_QTY` (`NUMBER(12,0)`), `BEFORE_QTY` (`NUMBER(12,0)`), `AFTER_QTY` (`NUMBER(12,0)`), `REMARK` (`VARCHAR2(200)` `SUBSTR`), `REG_DT` (`DATE`/`SYSDATE`, `TIMESTAMP` 권장) | `HIST_ID` (PK) | `ITEM_CD → TB_ITEM`, `ORDER_NO → TB_ORDER_MST` | C | `ORDER_NO`/`REMARK` `NULLABLE`, FK 실제 정의, 인덱스 `확인 필요 (DDL 미제공)` |
| **`TB_ORDER_MST`** | `Order` | `ORDER_NO` (`VARCHAR2(20)?`, `'ORD'+8+6=17자`), `CUST_ID` (`VARCHAR2(20)?`), `ORDER_DATE` (`VARCHAR2(8)` `'YYYYMMDD'`), `ORDER_STATUS` (`VARCHAR2(15)` `'CREATED'\|'CONFIRMED'\|'CANCELLED'`), `GROSS_AMT`/`DISCOUNT_AMT`/`TAX_AMT`/`NET_AMT` (`NUMBER(15,2)`), `MEMO` (`VARCHAR2(400)` `SUBSTR`), `REG_DT`/`UPD_DT` (`DATE`/`SYSDATE`, `TIMESTAMP` 권장) | `ORDER_NO` (PK — `DUP_VAL_ON_INDEX` 근거) | `CUST_ID → TB_CUST` | R/C/U | 정확한 컬럼 길이, `NULLABLE`, `ORDER_DATE`/`ORDER_STATUS` 인덱스 `확인 필요 (DDL 미제공)` |
| **`TB_ORDER_DTL`** | `Order` | `ORDER_NO` (`VARCHAR2(20)?`), `LINE_SEQ` (`NUMBER(5,0)`), `ITEM_CD` (`VARCHAR2(20)?`), `ORDER_QTY` (`NUMBER(12,0)`), `UNIT_PRICE` (`NUMBER(15,2)`), `DISCOUNT_RATE` (`NUMBER(5,4)`), `LINE_GROSS_AMT`/`LINE_DISC_AMT`/`LINE_TAX_AMT`/`LINE_NET_AMT` (`NUMBER(15,2)`), `LINE_STATUS` (`VARCHAR2(?)` `'ACTIVE'\|'CANCELLED'`), `REG_DT` (`DATE`/`SYSDATE`, `TIMESTAMP` 권장) | `(ORDER_NO, LINE_SEQ)` (복합 PK — `DUP_VAL_ON_INDEX` 근거) | `ORDER_NO → TB_ORDER_MST`, `ITEM_CD → TB_ITEM` | R/C/U | `LINE_STATUS` 길이, `UPD_DT` 유무, `NULLABLE`/DEFAULT `확인 필요 (DDL 미제공)` |
| **`TB_SETTLE_MST`** | `Settlement` | `SETTLE_DATE` (`VARCHAR2(8)` `'YYYYMMDD'`), `CUST_ID` (`%TYPE`), `SETTLE_NO` (`VARCHAR2(20)` `'STL'+8+6=17자`), `ORDER_CNT` (`%TYPE`), `GROSS_AMT`/`DISCOUNT_AMT`/`TAX_AMT`/`NET_AMT` (`%TYPE`), `SETTLE_STATUS` (`VARCHAR2(?)` `'DONE'`), `REG_DT`/`UPD_DT` (`DATE`/`SYSDATE`, `TIMESTAMP` 권장) | `(SETTLE_DATE, CUST_ID)` (복합 PK — `FORALL UPDATE WHERE` 근거), `SETTLE_NO` (UK 후보) | `CUST_ID → TB_CUST` | R/C/U | `%TYPE` 실데이터 타입/정밀도, `SETTLE_STATUS` 길이, `SETTLE_NO` UK 제약 `확인 필요 (DDL 미제공)` |

### 6.2 시퀀스 역추론 (4개)

| 시퀀스명 | 사용 위치 | 연결 테이블/컬럼 | 포맷 단서 | 미확정 사항 |
| :--- | :--- | :--- | :--- | :--- |
| `SEQ_ORDER_NO` | `fn_format_order_no.sql:13` | `TB_ORDER_MST.ORDER_NO` | `'ORD' \|\| YYYYMMDD \|\| LPAD(seq, 6, '0')`, `NUMBER(10,0)` | `START WITH`, `INCREMENT BY`, `MAXVALUE`, `CYCLE`, `CACHE` `확인 필요 (DDL 미제공)` |
| `SEQ_AUDIT_LOG` | `pkg_common_util.pkb:25` | `TB_AUDIT_LOG.LOG_ID` | 정수 ID | 속성 전체 `확인 필요 (DDL 미제공)` |
| `SEQ_INV_HIST` | `pkg_inventory.pkb:93` | `TB_INV_HIST.HIST_ID` | 정수 ID | 속성 전체 `확인 필요 (DDL 미제공)` |
| `SEQ_SETTLE_NO` | `pkg_settlement.pkb:59` | `TB_SETTLE_MST.SETTLE_NO` | `'STL' \|\| YYYYMMDD \|\| LPAD(seq, 6, '0')` | 속성 전체 `확인 필요 (DDL 미제공)` |

---

## 7. `확인 필요` 에스컬레이션 목록 (총 18건)

| ID | 구분 | 대상 | 불명확 내용 | 확인 요청 사항 | 해결 여부 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| UC-DDL-01 | DDL 미제공 | `TB_AUDIT_LOG` | `LOG_ID` 정밀도, 컬럼 `NULLABLE`/DEFAULT, 미참조 컬럼, PK/인덱스 | 실제 `CREATE TABLE` DDL 제공 | 미해결 |
| UC-DDL-02 | DDL 미제공 | `TB_CUST` | `CUST_NAME` 길이, `REG_DT` 유무, `CREDIT_LIMIT`/`BALANCE_AMT` 정밀도, `CHECK`/`NOT NULL` | 실제 `CREATE TABLE` DDL 제공 | 미해결 |
| UC-DDL-03 | DDL 미제공 | `TB_ITEM` | `ITEM_CD` 정확한 길이, 미참조 컬럼(`ITEM_NAME` 등), `REG_DT` 유무, `SALE_YN`/`TAX_TYPE` `CHECK` 제약 | 실제 `CREATE TABLE` DDL 제공 | 미해결 |
| UC-DDL-04 | DDL 미제공 | `TB_INV_HIST` | `ORDER_NO`/`REMARK` `NULLABLE`, FK 실제 선언 여부, `HIST_ID` 정밀도, 인덱스 | 실제 `CREATE TABLE` DDL 제공 | 미해결 |
| UC-DDL-05 | DDL 미제공 | `TB_ORDER_MST` | `ORDER_NO`/`CUST_ID` 정확한 길이, `ORDER_STATUS` 제약, `MEMO` `NULLABLE`, 조회용 인덱스 | 실제 `CREATE TABLE` DDL 제공 | 미해결 |
| UC-DDL-06 | DDL 미제공 | `TB_ORDER_DTL` | `LINE_STATUS` 길이, `UPD_DT` 유무, 복합 PK 실제 선언 및 `FK ON DELETE` 정책 | 실제 `CREATE TABLE` DDL 제공 | 미해결 |
| UC-DDL-07 | DDL 미제공 | `TB_SETTLE_MST` | `%TYPE`으로 참조된 `CUST_ID`, `ORDER_CNT`, `NET_AMT` 등의 실정밀도, `SETTLE_STATUS` 길이, `SETTLE_NO` UK 제약 | 실제 `CREATE TABLE` DDL 제공 | 미해결 |
| UC-DDL-08 | DDL 미제공 | 시퀀스 4종 (`SEQ_ORDER_NO`, `SEQ_AUDIT_LOG`, `SEQ_INV_HIST`, `SEQ_SETTLE_NO`) | `START WITH`, `INCREMENT BY`, `MAXVALUE`, `MINVALUE`, `CYCLE`/`NOCYCLE`, `CACHE` 설정 | 실제 `CREATE SEQUENCE` DDL 제공 (6자리 `LPAD` 초과 시 동작 확인 포함) | 미해결 |
| UC-DDL-09 | DDL 미제공 | 날짜/문자 타입 규약 (`REG_DT`, `UPD_DT`, `ORDER_DATE`, `SETTLE_DATE`, `SALE_YN`, `TAX_TYPE`) | `DATE` 시분초 포함 여부(기본 `TIMESTAMP` 바인딩 권고), `CHAR(1)` 공백 패딩 여부, `VARCHAR2(8)` `'YYYYMMDD'` 유효성 제약 | DDL 및 운영 데이터 샘플 확인 (Wave 1 `@LegacyNote("[DDL-INFERRED] ...")` 추적 필수) | 미해결 |
| UC-EXT-01 | 외부 호출 미확정 | `PKG_COMMON_UTIL.FUNC_UNUSED_LEGACY_PING` | 내부 호출 0건, `'LEGACY_PONG_9I'` 반환 — `[EX-DEAD]` 후보 | `.pks` 공개 여부 및 C++/외부 배치/모니터링 호출 부재 확인 | 미해결 |
| UC-EXT-02 | 외부 호출 미확정 | `PKG_INVENTORY.PROC_LEGACY_DUMP_STOCK` | 내부 호출 0건, 무동작 `COUNT(1)` — `[EX-DEAD]` 후보 | `.pks` 공개 여부 및 C++/외부 호출 부재 확인 | 미해결 |
| UC-EXT-03 | 외부 호출 미확정 | `PKG_ORDER.PROC_GET_ORDER_LIST` | 내부 호출 0건 (`SYS_REFCURSOR` + 페이징) — C++ 진입점 유력 | C++ 호출 위치 및 반환 컬럼명/정렬/페이징 계약 확인 | 미해결 |
| UC-EXT-04 | 외부 호출 미확정 | `PKG_ORDER.PROC_CANCEL_ORDER` | 내부 호출 0건 — C++ 진입점 유력 | C++ 호출 위치 및 중복 취소 오류코드(`-20220`) 처리 계약 확인 | 미해결 |
| UC-EXT-05 | 외부 호출 미확정 | `PKG_ORDER.PROC_PLACE_ORDER_MAIN` | 내부 호출 0건 — C++ 메인 진입점 유력 | C++ 호출 위치 및 `p_err_code`/`p_err_msg` 반환 vs Unchecked 예외 전파 계약 확인 | 미해결 |
| UC-EXT-06 | 외부 호출 미확정 | `PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY` | 내부 호출 0건 (`SYS_REFCURSOR`) — C++ 조회 진입점 유력 | C++ 호출 위치 및 기간 조건(`NULL` 허용 여부)/결과 컬럼 계약 확인 | 미해결 |
| UC-EXT-07 | 외부 호출 미확정 | `PKG_SETTLEMENT.PROC_RUN_DAILY_SETTLE_BATCH` | 내부 호출 0건 — C++/배치 스케줄러 진입점 유력 | 외부 스케줄러/C++ 호출 위치 및 청크 커밋·실패 시 재실행 멱등성 계약 확인 | 미해결 |
| UC-PKS-01 | `.pks` 미제공 | `PKG_COMMON_UTIL`, `PKG_INVENTORY`, `PKG_ORDER`, `PKG_SETTLEMENT` | 18개 패키지 멤버의 `PUBLIC`/`PRIVATE` 가시성, 패키지 전역 상수/타입, 오버로딩 및 외부 호출 인터페이스 미확정 | 4개 `.pks` 파일 제공 | 미해결 |
| UC-ENV-01 | 업무 계약/임계치 | `PROC_PLACE_ORDER_MAIN` / `PROC_RELEASE_ORDER_STOCK` | `p_items_spec` 최대 길이(`2000`) 및 구분자(`\|`, `:`) 규칙, 주문당 `TB_ORDER_DTL` 최대 라인 수(대용량 시 `[EX-PERF]` 승격 여부), `ROUND` 방식(`HALF_UP`) | 운영 데이터 특성 및 C++ 입력 포맷 명세 확인 | 미해결 |

---

## 8. 분석 소스 파일 스냅샷 (재수행/증분 변경 감지 기준)

> 재수행(`RERUN` / `PARTIAL`) 시 `01_analyzer_labeler`는 아래 `SHA-256 앞 12자`를 현재 입력 파일과 비교하여 `신규(Added)` / `변경(Modified)` / `유지(Unchanged)` / `미존재 후보(Missing)`를 판별합니다.

| 파일 경로 | `SHA-256 (12자)` | 줄 수 | 상태 | 최종 분석일 (KST) |
| :--- | :--- | ---: | :--- | :--- |
| `docs/sample/fn_calc_vat.sql` | `58fee455eb2a` | 19 | `유지` | `2026-12-25` |
| `docs/sample/fn_get_cust_grade_name.sql` | `7167bab0e4bf` | 17 | `유지` | `2026-12-25` |
| `docs/sample/fn_format_order_no.sql` | `d8d579f51ceb` | 19 | `유지` | `2026-12-25` |
| `docs/sample/pkg_common_util.pkb` | `5624b5b327b0` | 89 | `유지` | `2026-12-25` |
| `docs/sample/pkg_inventory.pkb` | `79cfd2f42254` | 158 | `유지` | `2026-12-25` |
| `docs/sample/pkg_order.pkb` | `f7214cce61bd` | 408 | `유지` | `2026-12-25` |
| `docs/sample/pkg_settlement.pkb` | `be5324b995e2` | 163 | `유지` | `2026-12-25` |
