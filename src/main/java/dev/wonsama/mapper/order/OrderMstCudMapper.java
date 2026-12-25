package dev.wonsama.mapper.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.order.OrderMstCancelReq;
import dev.wonsama.dto.order.OrderMstConfirmReq;
import dev.wonsama.dto.order.OrderMstInsertReq;
import org.apache.ibatis.annotations.Mapper;

/**
 * {@code TB_ORDER_MST} Main Table 변경 전용 MyBatis CUD Mapper.
 */
@Mapper
@LegacyRef(value = "PKG_ORDER.PROC_PLACE_ORDER_MAIN", source = "docs/sample/pkg_order.pkb:255-405")
@LegacyNote("[DDL-INFERRED] TB_ORDER_MST Main Table CUD Mapper (UC-DDL-05)")
public interface OrderMstCudMapper {

    /**
     * {@code TB_ORDER_MST} 주문 마스터 단건 등록.
     *
     * @param req 주문 마스터 등록 요청
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_ORDER.PROC_PLACE_ORDER_MAIN", source = "docs/sample/pkg_order.pkb:307-314")
    int insertOrderMst(OrderMstInsertReq req);

    /**
     * {@code TB_ORDER_MST} 주문 확정 상태 및 합계 금액 갱신.
     *
     * @param req 주문 확정 요청
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_ORDER.PROC_PLACE_ORDER_MAIN", source = "docs/sample/pkg_order.pkb:363-370")
    int updateOrderMstConfirm(OrderMstConfirmReq req);

    /**
     * {@code TB_ORDER_MST} 주문 취소 상태 및 메모 갱신.
     *
     * @param req 주문 취소 요청
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_ORDER.PROC_CANCEL_ORDER", source = "docs/sample/pkg_order.pkb:229-233")
    int updateOrderMstCancel(OrderMstCancelReq req);
}
