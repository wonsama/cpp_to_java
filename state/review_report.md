# Quality Gate Review Report (`state/review_report.md`)

- **담당 Agent:** `06_reviewer_verifier`
- **규칙:** Gate 결과가 **`PASS`**일 때만 다음 Wave로 진행한다. 프로덕션 코드는 직접 수정하지 않고 담당 Agent에 수정을 위임한다.

## Gate 진행 현황

| Gate | 대상 Wave | 결과 (`PENDING`/`PASS`/`FAIL`/`BLOCKED`) | `CALLABLE` 건수 | 계층 위반 건수 | 미처리 요청 건수 | 검증 일시 |
| :--- | :--- | :--- | ---: | ---: | ---: | :--- |
| **Gate 1** | Wave 1 (`1Lv`, `2Lv`) | `PASS` | 0 | 0 | 0 | `2026-12-25 20:36 KST` |
| **Gate 2** | Wave 2 (`3Lv`) | `PASS` | 0 | 0 | 0 | `2026-12-25 20:43 KST` |
| **Gate 3** | Wave 3 (`4Lv` + Diff) | `PASS` | 0 | 0 | 0 | `2026-12-25 20:50 KST` |

---

## Gate 상세 기록

### Gate 1 — Wave 1 (`1Lv`, `2Lv`)
- **결과:** `PASS` *(DML-Only Blind Mode, `local` 프로파일 — `docs/sample/archived/` 미접근, `src/main/` 미수정)*
- **검증 일시:** `2026-12-25 20:36 KST`
- **검사 항목:**
  - [x] `statementType="CALLABLE"` **0건** (`CallableStatement` / `prepareCall` 포함 `src/main/` 전체 **0건**)
  - [x] `2Lv`의 `Mapper` 직접 호출 및 타 `2Lv` 이상 호출 **0건** (`1Lv` 14종 단일 Main Table `Mapper`만 참조, 교차 Service 호출 **0건** / `2Lv` 10종 `dev.wonsama.mapper.*` 및 `2Lv~4Lv` 참조 **0건**)
  - [x] 네이밍 접두사(`selectOne*`, `selectList*`, `selectCount*`, `insert*`, `update*`, `delete*`, `merge*`) 준수 (`Mapper.java` ↔ `Mapper.xml` **27/27** ID 일치, `1Lv` `~Select`/`~Update` 14종, `2Lv` `~Function`/`~Procedure` 10종)
  - [x] DTO 역할 기반 명명(`*Cond`, `*Req`, `*Res`) 준수 (`src/main/java/dev/wonsama/dto/` **19/19**, 번호형 DTO **0건**)
  - [x] `@LegacyRef` 및 `[EX-*]` / `@LegacyNote` 누락 **0건** (클래스 **50/50**: DTO 19/19, Mapper 7/7, 1Lv 14/14, 2Lv 10/10 / 메서드 **64/64**: Mapper 27/27, 1Lv 27/27, 2Lv 서비스 메서드 10/10; `CT-001..004`, `CT-007..009`, `CT-012..014`, `CT-020` 일치; `[DDL-INFERRED]` DTO 18/19 클래스 + `OrderSearchCond` 5개 필드)
  - [x] Oracle `NULL` 바인딩 `jdbcType` 누락 **0건** (`#{...}` **98/98** 명시, `${}` 보간 **0건**, Oracle 9i 비호환 키워드 **0건**, `mergeSettleMst`는 `WHEN MATCHED` / `WHEN NOT MATCHED` 양쪽 절 구비 및 `DELETE WHERE` 미사용)
  - [x] `[EX-TX]` 트랜잭션 격리 확인 (`WriteAuditLogProcedure`: 별도 Spring `@Service` Bean, `@Transactional(propagation = Propagation.REQUIRES_NEW)`, self-invocation 없음, 예외 발생 시 rollback-only 마킹 후 삼킴)
  - [x] `state/registry.md` 동기화 및 `state/mapper_requests.md` Wave 1 `OPEN` **0건** (7 테이블 / 14 `1Lv` / 27 `RG-*` / 27 Mapper 메서드 / 19 DTO 디스크 100% 일치)
  - [x] `python3 scripts/render_docs_html.py --check` 통과 (`[PASS] state/*.html 5개 및 공용 assets 모두 최신 상태입니다.`)
  - [x] JUnit 5 + Mockito 단위 테스트 (`./mvnw test -Plocal`, JDK 11): **Tests run: 19, Failures: 0, Errors: 0, Skipped: 1** (`CommonLv2Test` 8, `CheckStockFunctionTest` 3, `OrderLv2Test` 4, `GetSettleSummaryProcedureTest` 1, `OraMigrationExceptionTest` 2 통과 / `OracleSmokeTest` 1건 오프라인 스킵)
- **정적 검사 증적 요약:**
  - `CALLABLE` 스캔 (`src/main/`): **0건**
  - Oracle 9i 금지 구문 (`FETCH FIRST`, `OFFSET ... ROWS`, `LISTAGG`, `REGEXP_*`, `MERGE ... DELETE WHERE`): **0건**
  - `${}` 보간: **0건** / `#{...}` `jdbcType` 누락: **0건** (총 27개 SQL 문, 98개 파라미터 바인딩)
  - `state/mapper_requests.md` `OPEN`: **0건**
- **수정 지시사항:** _(필수 반려 사항 없음 — 아래 비차단 `INFO` 관찰 사항만 후속 Wave 참고)_
  - **[INFO-1]** `src/main/java/dev/wonsama/service/lv2/order/ValidateOrderCreditProcedure.java:9-10` (`03_leaf_logic_lv2`): `Mapper` 직접 호출은 없으나 `TooManyResultsException`, `MyBatisSystemException`을 import하여 `-20299`로 변환 중. 엄격한 프레임워크 격리가 필요하면 후속 리팩터링 시 `1Lv` `CustSelect`로 변환 책임 이동 검토.
  - **[INFO-2]** `src/main/java/dev/wonsama/service/lv2/inventory/CheckStockFunction.java:63` (`CheckStockResult`), `src/main/java/dev/wonsama/service/lv2/order/CalcLineAmtFunction.java:56` (`CalcLineAmtResult`): `dto/` 외부의 내부 반환 홀더 클래스로 `*Result` 접미사 사용 (외부 재사용 필요 시 `*Res` DTO 승격 검토).
  - **[INFO-3]** `src/main/java/dev/wonsama/service/lv2/common/FormatOrderNoFunction.java:51`: `String.format("%06d", seq)`는 6자리 초과 시 절삭하지 않음 (`LPAD` 대비 동작 차이 — `@LegacyNote` 및 `UC-DDL-08` 기기록).
  - **[INFO-4]** `src/main/java/dev/wonsama/service/lv2/inventory/CheckStockFunction.java:49`: `saleYn == null`을 `"N"`으로 취급 (Oracle `NULL <> 'Y'`는 UNKNOWN으로 재고 비교 진행 — `UC-DDL-03` DDL 확인 시 점검).
  - **[INFO-5]** `OracleSmokeTest`: 오프라인 단위 테스트 단계로 `RUN_DB_SMOKE_TEST` 미설정 스킵 (`skipped: 1`). 실DB 기동/통합 및 Gate 3 Diff 단계에서 수행 예정.

### Gate 2 — Wave 2 (`3Lv ~Facade`)
- **결과:** `PASS` *(DML-Only Blind Mode, `local` 프로파일 — `docs/sample/archived/` 미접근, `src/main/` 미수정)*
- **검증 일시:** `2026-12-25 20:43 KST`
- **검사 항목:**
  - [x] `3Lv` 간 순환 참조 **0건** (단방향 Depth 규칙 준수: `D=2 → D=1`, `D=1 → D=0`, 3-color DFS 순환 탐지 **0건**)
  - [x] `3Lv`의 `Mapper` 직접 호출 및 `4Lv` 호출 **0건** (`dev.wonsama.mapper.*` import **0건**, `dev.wonsama.service.lv4.*` import **0건**, Lombok import **0건**)
  - [x] 네이밍 규칙 및 `@LegacyRef` / `[EX-*]` / `@LegacyNote` 누락 **0건** (`~Facade` 접미사 **8/8**, `@Service` **8/8**, 클래스 `@LegacyRef` **8/8**, public 서비스 메서드 `@LegacyRef` **8/8**, 클래스 `@LegacyNote` **8/8**; `CT-005`, `CT-006`, `CT-010`, `CT-011`, `CT-015`, `CT-016`, `CT-019` 예외 라벨 일치)
  - [x] `[EX-TX]` (`AUTONOMOUS_TRANSACTION` / 루프 커밋) 별도 빈 `Propagation.REQUIRES_NEW` 분리 확인 (`AdjustStockFacade` → 별도 Bean `WriteAuditLogProcedure` `@Transactional(REQUIRES_NEW)` 호출 및 `-20105` 예외 전 `WARN` 로그 기록 / `AggCustDailyFacade` 외부 `@Transactional` 미선언 + self-invocation 없음 → 별도 Bean `SettleChunkTxFacade` `@Transactional(REQUIRES_NEW)` 청크 단위 `CHUNK_SIZE = 500` 위임)
  - [x] `state/mapper_requests.md` Wave 2 `OPEN` **0건**
  - [x] `statementType="CALLABLE"` / `CallableStatement` / `prepareCall` (`src/main/` 전체): **0건**
  - [x] Oracle 9i 금지 SQL(`FETCH FIRST`, `OFFSET ... ROWS`, `LISTAGG`, `REGEXP_*`, `MERGE ... DELETE WHERE`) **0건** *(주석 제외; `SettleMstMapper.xml:74` 주석 언급만 존재)*, `${}` 보간 **0건**, `#{...}` `jdbcType=` 누락 **0건** (`98/98` 명시)
  - [x] 사전 검증 `python3 scripts/render_docs_html.py --check` 통과 (`[PASS] state/*.html 5개 및 공용 assets 모두 최신 상태입니다.`) *(※ `state/review_report.md` 갱신 후 재동기화는 Coordinator 수행)*
  - [x] JUnit 5 + Mockito 단위 테스트 (`./mvnw test -Plocal`, JDK 11 `11.0.33.1`): **Tests run: 36, Failures: 0, Errors: 0, Skipped: 1** (신규 `3Lv` **17건** 추가 통과: `CommonLv3Test` 2, `InventoryLv3Test` 5, `OrderLv3Test` 5, `SettlementLv3Test` 5 / 기존 `1Lv`/`2Lv`/공통 19건 통과 / `OracleSmokeTest` 1건 오프라인 스킵)
- **정적 검사 및 `3Lv` 의존성 DAG 증적:**
  - `3Lv` 대상 클래스 (**8종**): `CalcTaxFacade`(D=1), `NextOrderNoFacade`(D=1), `AdjustStockFacade`(D=1), `ReleaseOrderStockFacade`(D=2), `CreateOrderItemFacade`(D=2), `GetOrderListFacade`(D=1), `AggCustDailyFacade`(D=1), `SettleChunkTxFacade`(D=0, `[EX-TX]` Helper)
  - `3Lv → 3Lv` 엣지 (**4건**, 순환 **0건**, 단방향 위반 **0건**):
    - `ReleaseOrderStockFacade (D=2)` → `AdjustStockFacade (D=1)`
    - `CreateOrderItemFacade (D=2)` → `CalcTaxFacade (D=1)`
    - `CreateOrderItemFacade (D=2)` → `AdjustStockFacade (D=1)`
    - `AggCustDailyFacade (D=1)` → `SettleChunkTxFacade (D=0)`
  - `CALLABLE` 스캔 (`src/main/`): **0건** / `3Lv → Mapper`: **0건** / `3Lv → 4Lv`: **0건** / Lombok: **0건**
  - Oracle 9i 비호환 SQL(주석 제외): **0건** / `${}`: **0건** / `#{...}` `jdbcType` 누락: **0건** (`7` XML, `98` 바인딩)
  - `state/mapper_requests.md` `OPEN`: **0건**
- **수정 지시사항:** _(필수 반려 사항 없음 — 아래 비차단 `INFO` 관찰 사항만 후속 Wave 참고)_
  - **[INFO-6]** `CreateOrderItemFacade.java:142` (`CreateOrderItemResult`), `GetOrderListFacade.java:96` (`GetOrderListResult`), `AggCustDailyFacade.java:92` (`AggCustDailyResult`): `dto/` 외부 중첩 반환 홀더 클래스로 `*Result` 접미사 사용 (Gate 1 `[INFO-2]`와 동일; 외부 재사용 시 `*Res` DTO 승격 검토).
  - **[INFO-7]** `SettleChunkTxFacade.java:74`: `String.format("%06d", seq)`는 6자리 초과 시 절삭 미수행 (`LPAD` 대비 동작 차이 — `@LegacyNote` 및 `UC-DDL-08` 기기록).
  - **[INFO-8]** `OracleSmokeTest`: 오프라인 단위 테스트 단계로 `RUN_DB_SMOKE_TEST` 미설정 스킵 (`skipped: 1`). Gate 3 실DB 기동/Diff 단계에서 수행 예정.

### Gate 3 — Wave 3 (`4Lv ~Orchestrator` + Oracle-Java Diff)
- **결과:** `PASS` *(DML-Only Blind Mode, `local` 프로파일 — `docs/sample/archived/` 미접근, `src/main/` 미수정)*
- **검증 일시:** `2026-12-25 20:50 KST`
- **검사 항목:**
  - [x] `4Lv` 간 상호 호출 **0건** (`CancelOrderOrchestrator`, `PlaceOrderMainOrchestrator`, `RunDailySettleBatchOrchestrator` — 상호 참조 **0건**)
  - [x] `4Lv`의 `Mapper` 직접 호출 및 MyBatis import **0건** (`dev.wonsama.mapper.*`, `org.apache.ibatis.*`, `org.mybatis.*` **0건**, 주석/문자열 제외 실참조 확인 완료)
  - [x] 전체 계층 `statementType="CALLABLE"` / `CallableStatement` / `prepareCall` (`src/main/` 전체): **0건** *(※ `CallableStatement`는 AS-IS Oracle Diff 비교 목적으로만 `src/test/java/dev/wonsama/diff/OracleJavaDiffTest.java` 내부에 격리 사용)*
  - [x] Oracle 9i 금지 SQL(`FETCH FIRST`, `OFFSET ... ROWS`, `LISTAGG`, `REGEXP_*`, `MERGE ... DELETE WHERE`, XML 주석 제외): **0건**, `${}` 보간: **0건**, `#{...}` `jdbcType=` 누락: **0건** (`7` XML / `27` SQL 문 / `98` 파라미터 바인딩, `Mapper.java` ↔ `Mapper.xml` **27/27** ID 일치)
  - [x] 전체 4계층 단방향 호출 규칙 준수: `1Lv`(14종 → 단일 Mapper만 참조, 교차 Service **0건**), `2Lv`(10종 → `1Lv`만 참조, Mapper/`2Lv+` **0건**), `3Lv`(8종 → `1Lv`/`2Lv`/하위 Depth `3Lv`만 참조, 3-color DFS 순환 **0건**), `4Lv`(3종 → `1Lv~3Lv`만 참조, `4Lv↔4Lv`/Mapper/MyBatis **0건**), Lombok **0건**
  - [x] `4Lv` `@LegacyRef` / `@LegacyNote` / `[EX-TX]` / `[DDL-INFERRED]` 및 최종 `@Transactional` 경계 확인 (`CancelOrderOrchestrator`: 클래스+메서드 `@LegacyRef`/`@LegacyNote`, `@Transactional`, `CT-017` 정합 / `PlaceOrderMainOrchestrator`: 클래스+메서드 `@LegacyRef`/`@LegacyNote`, `[EX-TX]` + `@Transactional` + `rollbackOnly` + `WriteAuditLogProcedure(REQUIRES_NEW)`, `CT-018` 정합 / `RunDailySettleBatchOrchestrator`: 클래스+메서드 `@LegacyRef`/`@LegacyNote`, 외부 `@Transactional` 미선언 리플렉션 검증 완료, `CT-021` 정합)
  - [x] `state/mapper_requests.md` `OPEN` **0건**
  - [x] 사전 검증 `python3 scripts/render_docs_html.py --check` 통과 (`[PASS] state/*.html 5개 및 공용 assets 모두 최신 상태입니다.`) *(※ `state/review_report.md` 갱신 후 재동기화는 Coordinator 수행)*
  - [x] 오프라인 JUnit 5 + Mockito 단위 테스트 (`./mvnw test -Plocal`, JDK 11): **Tests run: 51, Failures: 0, Errors: 0, Skipped: 2** (신규 `4Lv` **14건** 통과: `CancelOrderOrchestratorTest` 4, `PlaceOrderMainOrchestratorTest` 6, `RunDailySettleBatchOrchestratorTest` 4 / 기존 `1Lv`~`3Lv`/공통 **35건** 통과 / `@EnabledIfEnvironmentVariable` 통합 테스트 2건 오프라인 스킵)
  - [x] **실DB AS-IS Oracle vs TO-BE Java 병행 검증(Diff) + Smoke 테스트** (`RUN_DB_SMOKE_TEST=true RUN_DB_DIFF_TEST=true ./mvnw test -Plocal -Dtest=OracleSmokeTest,OracleJavaDiffTest`, Oracle AI Database 26ai Free `23.26.4.0.0` / `ojdbc11 23.5.0.24.07`): **Tests run: 11, Failures: 0, Errors: 0, Skipped: 0** (`OracleSmokeTest` **3건** + `OracleJavaDiffTest` **8건** 전건 일치)
- **AS-IS Oracle vs TO-BE Java Diff 증적 (`OracleJavaDiffTest` 8건 전건 일치):**
  1. `diffFnCalcVat`: `FN_CALC_VAT` vs `CalcVatFunction` (과세 `'T'`, 면세 `'E'`, `0`, 음수, 반올림 경계 `12345`/`12355`/`1005`, `null` → 8케이스 일치)
  2. `diffFnGetCustGradeName`: `FN_GET_CUST_GRADE_NAME` vs `CustGradeNameFunction` (`VIP`, `GOLD`, `SILVER`, `BRONZE`, `null`, `'OTHER'`, `'  vip  '`, `''` → 8케이스 일치)
  3. `diffFuncGetDiscountRate`: `PKG_COMMON_UTIL.FUNC_GET_DISCOUNT_RATE` vs `GetDiscountRateFunction` (`CUST001`~`CUST004`, `'NO_SUCH'` → 5케이스 일치)
  4. `diffFuncCheckStock`: `PKG_INVENTORY.FUNC_CHECK_STOCK` vs `CheckStockFunction` (`ITEM-A01`, `ITEM-C03` 부족, `ITEM-Z99` 판매중지, 오류코드 `-20101`/`-20102` 일치)
  5. `diffFuncCalcLineAmt`: `PKG_ORDER.FUNC_CALC_LINE_AMT` vs `CalcLineAmtFunction` (정상 3케이스 + 오류코드 `-20203`/`-20204` 일치)
  6. `diffProcGetOrderListWithPagingAndGradeName`: `PKG_ORDER.PROC_GET_ORDER_LIST` vs `GetOrderListFacade` (페이지 1/2 `ROWNUM` 페이징 + `CONFIRMED` 필터, 총 건수·행·`CUST_GRADE_NAME`·금액 일치)
  7. `diffPlaceOrderMainAndCancelOrderEndToEnd`: `PROC_PLACE_ORDER_MAIN` + `PROC_CANCEL_ORDER` vs `PlaceOrderMainOrchestrator` + `CancelOrderOrchestrator` (`20991231`, `ITEM-A01:1|ITEM-B02:1` → `netAmt`, `errCode=0`, `TB_ORDER_MST`, `TB_ORDER_DTL`, `TB_CUST.BALANCE_AMT` delta `+175500`, `TB_ITEM.STOCK_QTY` delta `-1`, 취소 후 원상복구 및 `MEMO`/`CANCELLED` 완전 일치)
  8. `diffDailySettleBatchAndSettleSummary`: `PROC_RUN_DAILY_SETTLE_BATCH` + `PROC_GET_SETTLE_SUMMARY` vs `RunDailySettleBatchOrchestrator` + `GetSettleSummaryProcedure` (`20261224` 배치 결과·`errCode=0`·일자별 집계 및 `VIP_NET_AMT` 일치)
  - **테스트 종료 후 시드 DB 원복 검증:** `TB_ORDER_MST`=2, `TB_ORDER_DTL`=2, `TB_INV_HIST`=2, `TB_SETTLE_MST`=0, `TB_AUDIT_LOG`=0, `CUST001.BALANCE_AMT`=120000, `ITEM-A01.STOCK_QTY`=100, `ITEM-B02.STOCK_QTY`=50 확인 완료.
- **최종 정적 검사 요약 (`src/main/`):**
  - `CALLABLE` / `CallableStatement` / `prepareCall`: **0건**
  - Oracle 9i 금지 SQL (주석 제외): **0건** / `${}` 보간: **0건** / `#{...}` `jdbcType=` 누락: **0건** (`98/98` 명시)
  - 계층 위반 (`1Lv`/`2Lv`/`3Lv`/`4Lv` + `3Lv` 순환): **0건** / Lombok: **0건**
  - `state/mapper_requests.md` `OPEN`: **0건**
- **수정 지시사항:** _(필수 반려 사항 없음 — 아래 비차단 `INFO` 관찰 사항만 후속 운영/원격지 단계 참고)_
  - **[INFO-9]** `CancelOrderOrchestrator.java:99`, `PlaceOrderMainOrchestrator.java:258`, `RunDailySettleBatchOrchestrator.java:125`: `dto/` 외부 중첩 반환 홀더 클래스로 `*Result` 접미사 사용 (Gate 1/2 `[INFO-2]`, `[INFO-6]`과 동일; 외부 API 공개 시 `*Res` DTO 승격 검토).
  - **[INFO-10]** `OracleJavaDiffTest`는 로컬 Docker Oracle 26ai Free(`ojdbc11`) 기준으로 통과했으며, 원격지 Oracle 9i(`ojdbc6 11.2.0.4`) 접속 가능 시 동일 Diff 스위트 재실행 및 `UC-DDL-01..09`, `UC-EXT-01..07`, `UC-PKS-01`, `UC-ENV-01` 에스컬레이션 해소 권고.
  - **[INFO-11]** 최초 `OracleJavaDiffTest` 실행 시 Hikari 기본 `autoCommit=true` 상태에서 수동 `conn.commit()` 호출로 `ORA-17273`이 발생했으나, 테스트 코드에서 `conn.setAutoCommit(false)`/`finally` 원복으로 수정 후 시드 DB 원복 및 전건 통과 확인 완료 (`src/main/` 무변경).
