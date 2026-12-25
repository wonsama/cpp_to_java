package dev.wonsama.service.lv3.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.order.OrderListItemRes;
import dev.wonsama.dto.order.OrderSearchCond;
import dev.wonsama.service.lv1.order.OrderMstSelect;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

/**
 * 주문 목록 동적 페이징 조회 3Lv Facade ({@code Call Depth = 1}).
 *
 * <p>AS-IS {@code PKG_ORDER.PROC_GET_ORDER_LIST}의 {@code EXECUTE IMMEDIATE} 동적 SQL은
 * MyBatis {@code <where>/<if>} 정적 쿼리로, {@code FN_GET_CUST_GRADE_NAME}는 인라인 {@code DECODE}로,
 * {@code OUT p_total_cnt} / {@code OUT p_result_cur}는 {@link GetOrderListResult}로 전환하였다.
 */
@Service
@LegacyRef(value = "PKG_ORDER.PROC_GET_ORDER_LIST", source = "docs/sample/pkg_order.pkb:60-144")
@LegacyNote("[EX-DYN] [EX-DBFUNC] EXECUTE IMMEDIATE -> MyBatis <where>/<if> 정적화(${} 금지), "
        + "FN_GET_CUST_GRADE_NAME -> 인라인 DECODE, SYS_REFCURSOR -> GetOrderListResult 분리. "
        + "외부 C++ 호출 계약 확인 필요 (UC-EXT-03)")
public class GetOrderListFacade {

    private static final int DEFAULT_PAGE_NO = 1;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 200;

    private final OrderMstSelect orderMstSelect;

    public GetOrderListFacade(OrderMstSelect orderMstSelect) {
        this.orderMstSelect = orderMstSelect;
    }

    /**
     * 검색 조건 및 페이징 기준 주문 총 건수와 목록을 조회한다.
     *
     * <p>페이지 번호가 1 미만이면 1로, 페이지 크기가 1 미만 또는 200 초과면 20으로 보정한다.
     * Oracle 빈 문자열 {@code NULL} 동등성을 위해 빈 문자열 조건은 {@code null}로 정규화한다.
     *
     * @param custId      고객 ID (nullable)
     * @param orderStatus 주문 상태 (nullable)
     * @param fromDate    주문일자 시작일 {@code YYYYMMDD} (nullable)
     * @param toDate      주문일자 종료일 {@code YYYYMMDD} (nullable)
     * @param minNetAmt   최소 순주문금액 (nullable)
     * @param pageNo      페이지 번호 (1-based, null/&lt;1 시 1)
     * @param pageSize    페이지 크기 (1~200, 범위 외 시 20)
     * @return 총 건수 및 현재 페이지 주문 목록 ({@link GetOrderListResult})
     */
    @Transactional(readOnly = true)
    @LegacyRef(value = "PKG_ORDER.PROC_GET_ORDER_LIST", source = "docs/sample/pkg_order.pkb:60-144")
    @LegacyNote("[EX-DYN] [EX-DBFUNC] Oracle 9i 2중 ROWNUM 페이징 + 인라인 DECODE + SYS_REFCURSOR 제거")
    public GetOrderListResult getOrderList(String custId,
                                           String orderStatus,
                                           String fromDate,
                                           String toDate,
                                           BigDecimal minNetAmt,
                                           Integer pageNo,
                                           Integer pageSize) {
        int safePageNo = (pageNo == null || pageNo < 1) ? DEFAULT_PAGE_NO : pageNo;
        int safePageSize = (pageSize == null || pageSize < 1 || pageSize > MAX_PAGE_SIZE)
                ? DEFAULT_PAGE_SIZE
                : pageSize;

        int startRn = (safePageNo - 1) * safePageSize + 1;
        int endRn = safePageNo * safePageSize;

        OrderSearchCond cond = new OrderSearchCond();
        cond.setCustId(normalizeOracleNull(custId));
        cond.setOrderStatus(normalizeOracleNull(orderStatus));
        cond.setFromDate(normalizeOracleNull(fromDate));
        cond.setToDate(normalizeOracleNull(toDate));
        cond.setMinNetAmt(minNetAmt);
        cond.setStartRowNum(startRn);
        cond.setEndRowNum(endRn);

        Long totalCntObj = orderMstSelect.selectCountOrdersByCond(cond);
        long totalCnt = totalCntObj != null ? totalCntObj : 0L;

        List<OrderListItemRes> items = orderMstSelect.selectListOrdersByCond(cond);
        List<OrderListItemRes> safeItems = items != null ? items : Collections.emptyList();

        return new GetOrderListResult(totalCnt, safeItems);
    }

    private String normalizeOracleNull(String value) {
        return (value == null || value.isEmpty()) ? null : value;
    }

    /**
     * {@code PROC_GET_ORDER_LIST}의 {@code OUT p_total_cnt} 및 {@code OUT p_result_cur} 분리 반환 객체.
     */
    public static final class GetOrderListResult {

        private final long totalCnt;
        private final List<OrderListItemRes> items;

        public GetOrderListResult(long totalCnt, List<OrderListItemRes> items) {
            this.totalCnt = totalCnt;
            this.items = items;
        }

        public long getTotalCnt() {
            return totalCnt;
        }

        public List<OrderListItemRes> getItems() {
            return items;
        }
    }
}
