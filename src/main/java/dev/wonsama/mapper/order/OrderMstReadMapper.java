package dev.wonsama.mapper.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.order.DailyOrderAggRes;
import dev.wonsama.dto.order.OrderListItemRes;
import dev.wonsama.dto.order.OrderMstRes;
import dev.wonsama.dto.order.OrderSearchCond;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * {@code TB_ORDER_MST} Main Table 조회 전용 MyBatis Read Mapper.
 */
@Mapper
@LegacyRef(value = "PKG_ORDER.PROC_GET_ORDER_LIST", source = "docs/sample/pkg_order.pkb:60-144")
@LegacyNote("[DDL-INFERRED] TB_ORDER_MST Main Table Read Mapper (UC-DDL-05)")
public interface OrderMstReadMapper {

    /**
     * {@code SEQ_ORDER_NO.NEXTVAL} 채번.
     *
     * @return 다음 주문번호 시퀀스 값
     */
    @LegacyRef(value = "FN_FORMAT_ORDER_NO", source = "docs/sample/fn_format_order_no.sql:13-15")
    @LegacyNote("[EX-DBFUNC] [RW-PRIMARY] SEQ_ORDER_NO.NEXTVAL 비-CALLABLE selectOne 래핑 (UC-DDL-08 속성 확인 필요; 추후 R/W DataSource 물리 분리 시 Primary(RW) 커넥션 사용 필수)")
    Long selectOneNextOrderNo();

    /**
     * 주문번호 기준 비관적 행 잠금 단건 조회 ({@code FOR UPDATE}).
     *
     * @param orderNo 주문번호
     * @return 주문 마스터 정보 (미존재 시 {@code null})
     */
    @LegacyRef(value = "PKG_ORDER.PROC_CANCEL_ORDER", source = "docs/sample/pkg_order.pkb:217-221")
    @LegacyNote("[RW-PRIMARY] FOR UPDATE 행 잠금 조회 — 추후 R/W DataSource 물리 분리 시 Primary(RW) 커넥션 사용 필수")
    OrderMstRes selectOneOrderMstForUpdate(@Param("orderNo") String orderNo);

    /**
     * 동적 조건 기준 주문 건수 조회.
     *
     * @param cond 검색 조건
     * @return 총 주문 건수
     */
    @LegacyRef(value = "PKG_ORDER.PROC_GET_ORDER_LIST", source = "docs/sample/pkg_order.pkb:117-121")
    @LegacyNote("[EX-DYN] EXECUTE IMMEDIATE 동적 WHERE → MyBatis <where>/<if> 정적화 (${} 금지)")
    Long selectCountOrdersByCond(OrderSearchCond cond);

    /**
     * 동적 조건 기준 주문 목록 페이징 조회 (Oracle 9i 2중 {@code ROWNUM} 페이징).
     *
     * @param cond 검색 조건 및 페이징 범위
     * @return 주문 목록 항목 리스트
     */
    @LegacyRef(value = "PKG_ORDER.PROC_GET_ORDER_LIST", source = "docs/sample/pkg_order.pkb:123-143")
    @LegacyNote("[EX-DYN] [EX-DBFUNC] MyBatis <where>/<if> 정적화 + FN_GET_CUST_GRADE_NAME DECODE 인라인 + Oracle 9i ROWNUM 페이징")
    List<OrderListItemRes> selectListOrdersByCond(OrderSearchCond cond);

    /**
     * 정산일자 기준 확정 주문 고객별 집계 목록 조회.
     *
     * @param settleDate 정산일자 ({@code YYYYMMDD})
     * @return 고객별 일일 집계 목록
     */
    @LegacyRef(value = "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY", source = "docs/sample/pkg_settlement.pkb:9-19")
    List<DailyOrderAggRes> selectListDailyOrderAgg(@Param("settleDate") String settleDate);
}
