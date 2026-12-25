package dev.wonsama.service.lv1.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.order.DailyOrderAggRes;
import dev.wonsama.dto.order.OrderListItemRes;
import dev.wonsama.dto.order.OrderMstRes;
import dev.wonsama.dto.order.OrderSearchCond;
import dev.wonsama.mapper.order.OrderMstReadMapper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * {@code TB_ORDER_MST} 조회 전담 1Lv Service.
 */
@Service
@LegacyRef(value = "PKG_ORDER.PROC_GET_ORDER_LIST", source = "docs/sample/pkg_order.pkb:60-144")
public class OrderMstSelect {

    private final OrderMstReadMapper orderMstReadMapper;

    public OrderMstSelect(OrderMstReadMapper orderMstReadMapper) {
        this.orderMstReadMapper = orderMstReadMapper;
    }

    /**
     * {@code SEQ_ORDER_NO.NEXTVAL} 채번.
     *
     * @return 다음 주문번호 시퀀스 값
     */
    @LegacyRef(value = "FN_FORMAT_ORDER_NO", source = "docs/sample/fn_format_order_no.sql:13-15")
    @LegacyNote("[EX-DBFUNC] SEQ_ORDER_NO.NEXTVAL 비-CALLABLE 래핑")
    public Long selectOneNextOrderNo() {
        return orderMstReadMapper.selectOneNextOrderNo();
    }

    /**
     * 주문번호 기준 비관적 행 잠금 단건 조회 ({@code FOR UPDATE}).
     *
     * @param orderNo 주문번호
     * @return 주문 마스터 정보 (미존재 시 {@code null})
     */
    @LegacyRef(value = "PKG_ORDER.PROC_CANCEL_ORDER", source = "docs/sample/pkg_order.pkb:217-221")
    public OrderMstRes selectOneOrderMstForUpdate(String orderNo) {
        return orderMstReadMapper.selectOneOrderMstForUpdate(orderNo);
    }

    /**
     * 동적 조건 기준 주문 건수 조회.
     *
     * @param cond 검색 조건
     * @return 총 주문 건수
     */
    @LegacyRef(value = "PKG_ORDER.PROC_GET_ORDER_LIST", source = "docs/sample/pkg_order.pkb:117-121")
    @LegacyNote("[EX-DYN] MyBatis <where>/<if> 정적화 (${} 금지)")
    public Long selectCountOrdersByCond(OrderSearchCond cond) {
        return orderMstReadMapper.selectCountOrdersByCond(cond);
    }

    /**
     * 동적 조건 기준 주문 목록 페이징 조회.
     *
     * @param cond 검색 조건 및 페이징 범위
     * @return 주문 목록 리스트
     */
    @LegacyRef(value = "PKG_ORDER.PROC_GET_ORDER_LIST", source = "docs/sample/pkg_order.pkb:123-143")
    @LegacyNote("[EX-DYN] [EX-DBFUNC] MyBatis 정적화 + 인라인 DECODE + Oracle 9i ROWNUM 페이징")
    public List<OrderListItemRes> selectListOrdersByCond(OrderSearchCond cond) {
        return orderMstReadMapper.selectListOrdersByCond(cond);
    }

    /**
     * 정산일자 기준 확정 주문 고객별 집계 목록 조회.
     *
     * @param settleDate 정산일자 ({@code YYYYMMDD})
     * @return 고객별 일일 집계 목록
     */
    @LegacyRef(value = "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY", source = "docs/sample/pkg_settlement.pkb:9-19")
    public List<DailyOrderAggRes> selectListDailyOrderAgg(String settleDate) {
        return orderMstReadMapper.selectListDailyOrderAgg(settleDate);
    }
}
