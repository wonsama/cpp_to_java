# Central Registry (`state/registry.md`)

- **초기화 담당:** `01_analyzer_labeler` (Main Table, 시퀀스/DB함수 체크리스트 및 AS-IS 인덱스 생성)
- **갱신 담당:** `02_core_mapper_lv1` (Wave 1에서 실제 Java 메서드 시그니처 및 DTO 등록/수정, 사후 `~ReadMapper` / `~CudMapper` 물리 분리 반영)
- **분석 모드:** **DML-Only Blind Mode** (DDL / `.pks` / C++ 호출처 미제공 — `docs/sample/archived/` 미접근)
- **조회 의무:** 모든 개발 Agent(`02`~`05`)는 코드 생성 전 반드시 이 문서를 먼저 조회하여 중복 쿼리·중복 DTO를 방지한다.
- **최종 갱신:** `2026-12-25` *(Post-Migration `~ReadMapper` / `~CudMapper` 물리 분리 반영 완료 — `02_core_mapper_lv1`)*

> **Wave 1 안내:** 모든 DTO 필드 타입 및 `jdbcType`은 DDL 미제공 상태에서 `.sql`/`.pkb` DML 단서로 역추론되었으며 `@LegacyNote("[DDL-INFERRED] ...")`로 추적됩니다. `REG_DT`/`UPD_DT` 등 `SYSDATE` 기반 `DATE` 컬럼은 `ojdbc6`/Oracle 9i 호환을 위해 `java.util.Date` + `jdbcType=TIMESTAMP`로 매핑합니다.
>
> **물리 분리 안내:** 모든 Main Table Mapper는 단일 `~Mapper`에서 조회 전용 **`~ReadMapper.java/.xml` (`<select>` 전용)**과 변경 전용 **`~CudMapper.java/.xml` (`<insert>/<update>/<delete>` 전용)**으로 물리 분리되었습니다. `SEQUENCE.NEXTVAL` 및 `FOR UPDATE` `<select>` 6건에는 `[RW-PRIMARY]` 주석/`@LegacyNote`가 표시되어 있습니다.

---

## 1. Main Table / Mapper 인덱스

| Main Table | 추정 도메인 | Read Mapper (`dev.wonsama.mapper.*`) | Read XML (`src/main/resources/mapper/*`) | Cud Mapper (`dev.wonsama.mapper.*`) | Cud XML (`src/main/resources/mapper/*`) | 1Lv Select 클래스 (`service/lv1/*`) | 1Lv Update 클래스 (`service/lv1/*`) | 관측 CRUD | 역추론 PK / 비고 (`확인 필요`) | 상태 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `TB_AUDIT_LOG` | `common` | `common.AuditLogReadMapper` | `common/AuditLogReadMapper.xml` | `common.AuditLogCudMapper` | `common/AuditLogCudMapper.xml` | `common.AuditLogSelect` | `common.AuditLogUpdate` | C | PK 후보: `LOG_ID` (`SEQ_AUDIT_LOG`, `[RW-PRIMARY]`). `확인 필요 (DDL 미제공: 길이·NULLABLE·인덱스)` | 완료 |
| `TB_CUST` | `common` | `common.CustReadMapper` | `common/CustReadMapper.xml` | `common.CustCudMapper` | `common/CustCudMapper.xml` | `common.CustSelect` | `common.CustUpdate` | R/U | PK 후보: `CUST_ID` (`TOO_MANY_ROWS` 방어). `확인 필요 (DDL 미제공: CUST_NAME 길이·REG_DT 유무)` | 완료 |
| `TB_ITEM` | `inventory` | `inventory.ItemReadMapper` | `inventory/ItemReadMapper.xml` | `inventory.ItemCudMapper` | `inventory/ItemCudMapper.xml` | `inventory.ItemSelect` | `inventory.ItemUpdate` | R/U | PK 후보: `ITEM_CD`. `FOR UPDATE` 행 잠금 조회(`[RW-PRIMARY]`)·`CT-012` 건수 조회 포함. `확인 필요 (DDL 미제공: 길이·CHECK·미참조 컬럼)` | 완료 |
| `TB_INV_HIST` | `inventory` | `inventory.InvHistReadMapper` | `inventory/InvHistReadMapper.xml` | `inventory.InvHistCudMapper` | `inventory/InvHistCudMapper.xml` | `inventory.InvHistSelect` | `inventory.InvHistUpdate` | C | PK 후보: `HIST_ID` (`SEQ_INV_HIST`, `[RW-PRIMARY]`), FK 후보: `ITEM_CD`, `ORDER_NO`. `확인 필요 (DDL 미제공)` | 완료 |
| `TB_ORDER_MST` | `order` | `order.OrderMstReadMapper` | `order/OrderMstReadMapper.xml` | `order.OrderMstCudMapper` | `order/OrderMstCudMapper.xml` | `order.OrderMstSelect` | `order.OrderMstUpdate` | R/C/U | PK 후보: `ORDER_NO` (`DUP_VAL_ON_INDEX`), FK 후보: `CUST_ID`. `SEQ_ORDER_NO`·`FOR UPDATE` 조회(`[RW-PRIMARY]`)·`ROWNUM` 동적 페이징 목록·일일 집계 포함. `확인 필요 (DDL 미제공)` | 완료 |
| `TB_ORDER_DTL` | `order` | `order.OrderDtlReadMapper` | `order/OrderDtlReadMapper.xml` | `order.OrderDtlCudMapper` | `order/OrderDtlCudMapper.xml` | `order.OrderDtlSelect` | `order.OrderDtlUpdate` | R/C/U | 복합 PK 후보: `(ORDER_NO, LINE_SEQ)` (`DUP_VAL_ON_INDEX`), FK 후보: `ORDER_NO`, `ITEM_CD`. `확인 필요 (DDL 미제공)` | 완료 |
| `TB_SETTLE_MST` | `settlement` | `settlement.SettleMstReadMapper` | `settlement/SettleMstReadMapper.xml` | `settlement.SettleMstCudMapper` | `settlement/SettleMstCudMapper.xml` | `settlement.SettleMstSelect` | `settlement.SettleMstUpdate` | R/C/U | 복합 PK 후보: `(SETTLE_DATE, CUST_ID)`, UK 후보: `SETTLE_NO` (`[RW-PRIMARY]`). Oracle 9i `MERGE`(양쪽 절 필수) 및 `update`/`insert` 모두 제공. `확인 필요 (DDL 미제공: %TYPE 실정밀도)` | 완료 |

---

## 1.1 시퀀스 / DB 함수 체크리스트 (`[EX-DBFUNC]`)

| ID | AS-IS 객체 | 유형 | 사용처 (파일:라인) | 목표 래핑 위치 (비-`CALLABLE`) | 예외 라벨 | 확인 사항 (`확인 필요`) | 상태 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| DBF-001 | `SEQ_ORDER_NO.NEXTVAL` | Sequence | `fn_format_order_no.sql:13` (`FN_FORMAT_ORDER_NO`) | `OrderMstReadMapper.selectOneNextOrderNo` / `OrderMstSelect.selectOneNextOrderNo` (`RG-012`) | `[EX-DBFUNC]`, `[RW-PRIMARY]` | `START WITH`/`INCREMENT BY`/`MAXVALUE`/`CYCLE`/`CACHE` `확인 필요 (DDL 미제공)` | 완료 |
| DBF-002 | `SEQ_AUDIT_LOG.NEXTVAL` | Sequence | `pkg_common_util.pkb:25` (`PROC_WRITE_AUDIT_LOG`) | `AuditLogReadMapper.selectOneNextAuditLogId` / `AuditLogSelect.selectOneNextAuditLogId` (`RG-001`) | `[EX-DBFUNC]`, `[RW-PRIMARY]` | 시퀀스 속성 전체 `확인 필요 (DDL 미제공)` | 완료 |
| DBF-003 | `SEQ_INV_HIST.NEXTVAL` | Sequence | `pkg_inventory.pkb:93` (`PROC_ADJUST_STOCK`) | `InvHistReadMapper.selectOneNextInvHistId` / `InvHistSelect.selectOneNextInvHistId` (`RG-010`) | `[EX-DBFUNC]`, `[RW-PRIMARY]` | 시퀀스 속성 전체 `확인 필요 (DDL 미제공)` | 완료 |
| DBF-004 | `SEQ_SETTLE_NO.NEXTVAL` | Sequence | `pkg_settlement.pkb:59` (`PROC_AGG_CUST_DAILY`) | `SettleMstReadMapper.selectOneNextSettleNo` / `SettleMstSelect.selectOneNextSettleNo` (`RG-023`) | `[EX-DBFUNC]`, `[RW-PRIMARY]` | 시퀀스 속성 `확인 필요 (DDL 미제공)`. `mergeSettleMst`는 사전 채번된 `settleNo` 전달 | 완료 |
| DBF-005 | `FN_GET_CUST_GRADE_NAME` | DB Function (SQL 내 호출) | `pkg_order.pkb:130` (`PROC_GET_ORDER_LIST`) | `OrderMstReadMapper.xml` (`selectListOrdersByCond`, `RG-015`) 내 `DECODE` 인라인 | `[EX-DBFUNC]` | 원본 매핑 일치: `VIP`/`GOLD`/`SILVER`/`BRONZE`/기본 `'Unknown Grade'` (`NULL`→`'BRONZE'`) | 완료 |

---

## 2. 1Lv 메서드 레지스트리

| Registry ID | Main Table | 구분(R/CUD) | Mapper/XML ID | 1Lv Service.메서드 | 입력 DTO | 반환 타입 | `@LegacyRef` | 상태 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `RG-001` | `TB_AUDIT_LOG` | R *(RW-PRIMARY)* | `AuditLogReadMapper.selectOneNextAuditLogId` | `AuditLogSelect.selectOneNextAuditLogId()` | 없음 | `Long` | `PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG` | 완료 |
| `RG-002` | `TB_AUDIT_LOG` | CUD | `AuditLogCudMapper.insertAuditLog` | `AuditLogUpdate.insertAuditLog(req)` | `AuditLogInsertReq` | `int` | `PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG` | 완료 |
| `RG-003` | `TB_CUST` | R | `CustReadMapper.selectOneCustById` | `CustSelect.selectOneCustById(custId)` | `String custId` | `CustRes` | `PKG_ORDER.PROC_VALIDATE_ORDER_CREDIT` | 완료 |
| `RG-004` | `TB_CUST` | CUD | `CustCudMapper.updateCustBalanceAdd` | `CustUpdate.updateCustBalanceAdd(req)` | `CustBalanceUpdateReq` | `int` | `PKG_ORDER.PROC_PLACE_ORDER_MAIN` | 완료 |
| `RG-005` | `TB_CUST` | CUD | `CustCudMapper.updateCustBalanceSubtractFloorZero` | `CustUpdate.updateCustBalanceSubtractFloorZero(req)` | `CustBalanceUpdateReq` | `int` | `PKG_ORDER.PROC_CANCEL_ORDER` | 완료 |
| `RG-006` | `TB_ITEM` | R | `ItemReadMapper.selectOneItemByCd` | `ItemSelect.selectOneItemByCd(itemCd)` | `String itemCd` | `ItemRes` | `PKG_INVENTORY.FUNC_CHECK_STOCK` | 완료 |
| `RG-007` | `TB_ITEM` | R *(RW-PRIMARY)* | `ItemReadMapper.selectOneItemForUpdate` | `ItemSelect.selectOneItemForUpdate(itemCd)` | `String itemCd` | `ItemRes` | `PKG_INVENTORY.PROC_ADJUST_STOCK` | 완료 |
| `RG-008` | `TB_ITEM` | R | `ItemReadMapper.selectCountItems` | `ItemSelect.selectCountItems()` | 없음 | `Long` | `PKG_INVENTORY.PROC_LEGACY_DUMP_STOCK` | 완료 *(보류 후보)* |
| `RG-009` | `TB_ITEM` | CUD | `ItemCudMapper.updateItemStockQty` | `ItemUpdate.updateItemStockQty(req)` | `ItemStockUpdateReq` | `int` | `PKG_INVENTORY.PROC_ADJUST_STOCK` | 완료 |
| `RG-010` | `TB_INV_HIST` | R *(RW-PRIMARY)* | `InvHistReadMapper.selectOneNextInvHistId` | `InvHistSelect.selectOneNextInvHistId()` | 없음 | `Long` | `PKG_INVENTORY.PROC_ADJUST_STOCK` | 완료 |
| `RG-011` | `TB_INV_HIST` | CUD | `InvHistCudMapper.insertInvHist` | `InvHistUpdate.insertInvHist(req)` | `InvHistInsertReq` | `int` | `PKG_INVENTORY.PROC_ADJUST_STOCK` | 완료 |
| `RG-012` | `TB_ORDER_MST` | R *(RW-PRIMARY)* | `OrderMstReadMapper.selectOneNextOrderNo` | `OrderMstSelect.selectOneNextOrderNo()` | 없음 | `Long` | `FN_FORMAT_ORDER_NO` | 완료 |
| `RG-013` | `TB_ORDER_MST` | R *(RW-PRIMARY)* | `OrderMstReadMapper.selectOneOrderMstForUpdate` | `OrderMstSelect.selectOneOrderMstForUpdate(orderNo)` | `String orderNo` | `OrderMstRes` | `PKG_ORDER.PROC_CANCEL_ORDER` | 완료 |
| `RG-014` | `TB_ORDER_MST` | R | `OrderMstReadMapper.selectCountOrdersByCond` | `OrderMstSelect.selectCountOrdersByCond(cond)` | `OrderSearchCond` | `Long` | `PKG_ORDER.PROC_GET_ORDER_LIST` | 완료 |
| `RG-015` | `TB_ORDER_MST` | R | `OrderMstReadMapper.selectListOrdersByCond` | `OrderMstSelect.selectListOrdersByCond(cond)` | `OrderSearchCond` | `List<OrderListItemRes>` | `PKG_ORDER.PROC_GET_ORDER_LIST` | 완료 |
| `RG-016` | `TB_ORDER_MST` | R | `OrderMstReadMapper.selectListDailyOrderAgg` | `OrderMstSelect.selectListDailyOrderAgg(settleDate)` | `String settleDate` | `List<DailyOrderAggRes>` | `PKG_SETTLEMENT.PROC_AGG_CUST_DAILY` | 완료 |
| `RG-017` | `TB_ORDER_MST` | CUD | `OrderMstCudMapper.insertOrderMst` | `OrderMstUpdate.insertOrderMst(req)` | `OrderMstInsertReq` | `int` | `PKG_ORDER.PROC_PLACE_ORDER_MAIN` | 완료 |
| `RG-018` | `TB_ORDER_MST` | CUD | `OrderMstCudMapper.updateOrderMstConfirm` | `OrderMstUpdate.updateOrderMstConfirm(req)` | `OrderMstConfirmReq` | `int` | `PKG_ORDER.PROC_PLACE_ORDER_MAIN` | 완료 |
| `RG-019` | `TB_ORDER_MST` | CUD | `OrderMstCudMapper.updateOrderMstCancel` | `OrderMstUpdate.updateOrderMstCancel(req)` | `OrderMstCancelReq` | `int` | `PKG_ORDER.PROC_CANCEL_ORDER` | 완료 |
| `RG-020` | `TB_ORDER_DTL` | R | `OrderDtlReadMapper.selectListActiveOrderDtls` | `OrderDtlSelect.selectListActiveOrderDtls(orderNo)` | `String orderNo` | `List<OrderDtlRes>` | `PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK` | 완료 |
| `RG-021` | `TB_ORDER_DTL` | CUD | `OrderDtlCudMapper.insertOrderDtl` | `OrderDtlUpdate.insertOrderDtl(req)` | `OrderDtlInsertReq` | `int` | `PKG_ORDER.PROC_CREATE_ORDER_ITEM` | 완료 |
| `RG-022` | `TB_ORDER_DTL` | CUD | `OrderDtlCudMapper.updateOrderDtlStatus` | `OrderDtlUpdate.updateOrderDtlStatus(req)` | `OrderDtlStatusUpdateReq` | `int` | `PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK` | 완료 |
| `RG-023` | `TB_SETTLE_MST` | R *(RW-PRIMARY)* | `SettleMstReadMapper.selectOneNextSettleNo` | `SettleMstSelect.selectOneNextSettleNo()` | 없음 | `Long` | `PKG_SETTLEMENT.PROC_AGG_CUST_DAILY` | 완료 |
| `RG-024` | `TB_SETTLE_MST` | R | `SettleMstReadMapper.selectListSettleSummary` | `SettleMstSelect.selectListSettleSummary(cond)` | `SettleSummaryCond` | `List<SettleSummaryRes>` | `PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY` | 완료 |
| `RG-025` | `TB_SETTLE_MST` | CUD | `SettleMstCudMapper.updateSettleMst` | `SettleMstUpdate.updateSettleMst(req)` | `SettleMstSaveReq` | `int` | `PKG_SETTLEMENT.PROC_AGG_CUST_DAILY` | 완료 |
| `RG-026` | `TB_SETTLE_MST` | CUD | `SettleMstCudMapper.insertSettleMst` | `SettleMstUpdate.insertSettleMst(req)` | `SettleMstSaveReq` | `int` | `PKG_SETTLEMENT.PROC_AGG_CUST_DAILY` | 완료 |
| `RG-027` | `TB_SETTLE_MST` | CUD | `SettleMstCudMapper.mergeSettleMst` | `SettleMstUpdate.mergeSettleMst(req)` | `SettleMstSaveReq` | `int` | `PKG_SETTLEMENT.PROC_AGG_CUST_DAILY` | 완료 |

---

## 3. DTO 레지스트리

| DTO 클래스명 | 성격(`Cond`/`Req`/`Res`) | 패키지 경로 | 주요 필드 요약 | 사용 Mapper/Service | `@LegacyRef` |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `AuditLogInsertReq` | `Req` | `dev.wonsama.dto.common` | `logId`, `pkgName`, `procName`, `logLevel`, `errCode`, `refKey`, `logMsg` | `AuditLogCudMapper` / `AuditLogUpdate` | `PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG` |
| `CustRes` | `Res` | `dev.wonsama.dto.common` | `custId`, `custName`, `custGrade`, `custStatus`, `creditLimit`, `balanceAmt`, `updDt` | `CustReadMapper` / `CustSelect` | `PKG_ORDER.PROC_VALIDATE_ORDER_CREDIT` |
| `CustBalanceUpdateReq` | `Req` | `dev.wonsama.dto.common` | `custId`, `amount` | `CustCudMapper` / `CustUpdate` | `PKG_ORDER.PROC_PLACE_ORDER_MAIN` |
| `ItemRes` | `Res` | `dev.wonsama.dto.inventory` | `itemCd`, `stockQty`, `saleYn`, `safeStockQty`, `unitPrice`, `taxType`, `updDt` | `ItemReadMapper` / `ItemSelect` | `PKG_INVENTORY.FUNC_CHECK_STOCK` |
| `ItemStockUpdateReq` | `Req` | `dev.wonsama.dto.inventory` | `itemCd`, `stockQty` | `ItemCudMapper` / `ItemUpdate` | `PKG_INVENTORY.PROC_ADJUST_STOCK` |
| `InvHistInsertReq` | `Req` | `dev.wonsama.dto.inventory` | `histId`, `itemCd`, `orderNo`, `moveType`, `moveQty`, `beforeQty`, `afterQty`, `remark` | `InvHistCudMapper` / `InvHistUpdate` | `PKG_INVENTORY.PROC_ADJUST_STOCK` |
| `OrderSearchCond` | `Cond` | `dev.wonsama.dto.order` | `custId`, `orderStatus`, `fromDate`, `toDate`, `minNetAmt`, `startRowNum`, `endRowNum` | `OrderMstReadMapper` / `OrderMstSelect` | `PKG_ORDER.PROC_GET_ORDER_LIST` |
| `OrderListItemRes` | `Res` | `dev.wonsama.dto.order` | `orderNo`, `custId`, `custName`, `custGradeName`, `orderDate`, `orderStatus`, `grossAmt`, `discountAmt`, `taxAmt`, `netAmt`, `memo` | `OrderMstReadMapper` / `OrderMstSelect` | `PKG_ORDER.PROC_GET_ORDER_LIST` |
| `OrderMstRes` | `Res` | `dev.wonsama.dto.order` | `orderNo`, `custId`, `orderDate`, `orderStatus`, `grossAmt`, `discountAmt`, `taxAmt`, `netAmt`, `memo`, `regDt`, `updDt` | `OrderMstReadMapper` / `OrderMstSelect` | `PKG_ORDER.PROC_CANCEL_ORDER` |
| `OrderMstInsertReq` | `Req` | `dev.wonsama.dto.order` | `orderNo`, `custId`, `orderDate`, `orderStatus`, `grossAmt`, `discountAmt`, `taxAmt`, `netAmt`, `memo` | `OrderMstCudMapper` / `OrderMstUpdate` | `PKG_ORDER.PROC_PLACE_ORDER_MAIN` |
| `OrderMstConfirmReq` | `Req` | `dev.wonsama.dto.order` | `orderNo`, `grossAmt`, `discountAmt`, `taxAmt`, `netAmt` | `OrderMstCudMapper` / `OrderMstUpdate` | `PKG_ORDER.PROC_PLACE_ORDER_MAIN` |
| `OrderMstCancelReq` | `Req` | `dev.wonsama.dto.order` | `orderNo`, `reason` | `OrderMstCudMapper` / `OrderMstUpdate` | `PKG_ORDER.PROC_CANCEL_ORDER` |
| `DailyOrderAggRes` | `Res` | `dev.wonsama.dto.order` | `custId`, `orderCnt`, `grossAmt`, `discountAmt`, `taxAmt`, `netAmt` | `OrderMstReadMapper` / `OrderMstSelect` | `PKG_SETTLEMENT.PROC_AGG_CUST_DAILY` |
| `OrderDtlRes` | `Res` | `dev.wonsama.dto.order` | `orderNo`, `lineSeq`, `itemCd`, `orderQty`, `unitPrice`, `discountRate`, `lineGrossAmt`, `lineDiscAmt`, `lineTaxAmt`, `lineNetAmt`, `lineStatus`, `regDt` | `OrderDtlReadMapper` / `OrderDtlSelect` | `PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK` |
| `OrderDtlInsertReq` | `Req` | `dev.wonsama.dto.order` | `orderNo`, `lineSeq`, `itemCd`, `orderQty`, `unitPrice`, `discountRate`, `lineGrossAmt`, `lineDiscAmt`, `lineTaxAmt`, `lineNetAmt`, `lineStatus` | `OrderDtlCudMapper` / `OrderDtlUpdate` | `PKG_ORDER.PROC_CREATE_ORDER_ITEM` |
| `OrderDtlStatusUpdateReq` | `Req` | `dev.wonsama.dto.order` | `orderNo`, `lineSeq`, `lineStatus` | `OrderDtlCudMapper` / `OrderDtlUpdate` | `PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK` |
| `SettleSummaryCond` | `Cond` | `dev.wonsama.dto.settlement` | `fromDate`, `toDate` | `SettleMstReadMapper` / `SettleMstSelect` | `PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY` |
| `SettleSummaryRes` | `Res` | `dev.wonsama.dto.settlement` | `settleDate`, `custCnt`, `totalOrderCnt`, `totalGrossAmt`, `totalDiscAmt`, `totalTaxAmt`, `totalNetAmt`, `vipNetAmt` | `SettleMstReadMapper` / `SettleMstSelect` | `PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY` |
| `SettleMstSaveReq` | `Req` | `dev.wonsama.dto.settlement` | `settleDate`, `custId`, `settleNo`, `orderCnt`, `grossAmt`, `discountAmt`, `taxAmt`, `netAmt`, `settleStatus` | `SettleMstCudMapper` / `SettleMstUpdate` | `PKG_SETTLEMENT.PROC_AGG_CUST_DAILY` |
