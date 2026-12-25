# Simulated C++ Call Sites (AS-IS CALLABLE Inventory)

> 실제 C++ 소스에 접근할 수 없는 상황을 대체하기 위해, `01_analyzer_labeler`가 Wave 0 분석 시 입력으로 사용할 수 있는 **가상 C++ 호출 위치 명세**입니다.

| Call ID | C++ 파일:라인 | 호출 Oracle 대상 (`PKG.PROC`) | 호출 목적 | 파라미터 바인딩 (`IN` / `OUT` / `IN OUT` / `REF CURSOR`) |
| :--- | :--- | :--- | :--- | :--- |
| `CPP-001` | `src/order/OrderController.cpp:142` | `PKG_ORDER.PROC_PLACE_ORDER_MAIN` | 주문 등록 메인 진입점 | `IN(cust_id, order_date, items_spec, memo)`, `IN OUT(order_no)`, `OUT(net_amt, err_code, err_msg)` |
| `CPP-002` | `src/order/OrderController.cpp:218` | `PKG_ORDER.PROC_CANCEL_ORDER` | 주문 취소 | `IN(order_no, reason)`, `OUT(released_cnt, refund_amt)` |
| `CPP-003` | `src/order/OrderQueryHandler.cpp:75` | `PKG_ORDER.PROC_GET_ORDER_LIST` | 동적 조건 주문 목록 페이징 조회 | `IN(cust_id, order_status, from_date, to_date, min_net_amt, page_no, page_size)`, `OUT(total_cnt, SYS_REFCURSOR)` |
| `CPP-004` | `src/batch/DailySettleJob.cpp:54` | `PKG_SETTLEMENT.PROC_RUN_DAILY_SETTLE_BATCH` | 일일 정산 배치 진입점 | `IN(settle_date)`, `OUT(proc_cnt, tot_net_amt, err_code, err_msg)` |
| `CPP-005` | `src/report/SettleReportService.cpp:89` | `PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY` | 기간별 정산 요약 조회 | `IN(from_date, to_date)`, `OUT(SYS_REFCURSOR)` |

## 의도적 미호출(Dead Code) 대상
- `PKG_COMMON_UTIL.FUNC_UNUSED_LEGACY_PING` — C++ 및 타 패키지 호출 0건 → `[EX-DEAD]` 예상
- `PKG_INVENTORY.PROC_LEGACY_DUMP_STOCK` — C++ 및 타 패키지 호출 0건 → `[EX-DEAD]` 예상

## 가상 Pro*C / OCCI 호출 스니펫 예시
```cpp
// src/order/OrderController.cpp:142
// BEGIN PKG_ORDER.PROC_PLACE_ORDER_MAIN(:cust_id, :order_date, :items_spec, :memo, :order_no, :net_amt, :err_code, :err_msg); END;

// src/order/OrderQueryHandler.cpp:75
// BEGIN PKG_ORDER.PROC_GET_ORDER_LIST(:cust_id, :status, :from_dt, :to_dt, :min_amt, :page, :size, :total_cnt, :cur); END;

// src/batch/DailySettleJob.cpp:54
// BEGIN PKG_SETTLEMENT.PROC_RUN_DAILY_SETTLE_BATCH(:settle_date, :proc_cnt, :tot_net_amt, :err_code, :err_msg); END;
```
