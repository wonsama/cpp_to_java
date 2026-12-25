package dev.wonsama.service.lv1.order;

import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.order.OrderMstCancelReq;
import dev.wonsama.dto.order.OrderMstConfirmReq;
import dev.wonsama.dto.order.OrderMstInsertReq;
import dev.wonsama.mapper.order.OrderMstCudMapper;
import org.springframework.stereotype.Service;

/**
 * {@code TB_ORDER_MST} 변경 전담 1Lv Service.
 */
@Service
@LegacyRef(value = "PKG_ORDER.PROC_PLACE_ORDER_MAIN", source = "docs/sample/pkg_order.pkb:307-370")
public class OrderMstUpdate {

    private final OrderMstCudMapper orderMstCudMapper;

    public OrderMstUpdate(OrderMstCudMapper orderMstCudMapper) {
        this.orderMstCudMapper = orderMstCudMapper;
    }

    /**
     * {@code TB_ORDER_MST} 단건 등록.
     *
     * @param req 주문 마스터 등록 요청
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_ORDER.PROC_PLACE_ORDER_MAIN", source = "docs/sample/pkg_order.pkb:307-314")
    public int insertOrderMst(OrderMstInsertReq req) {
        return orderMstCudMapper.insertOrderMst(req);
    }

    /**
     * {@code TB_ORDER_MST} 주문 확정 상태 및 합계 금액 갱신.
     *
     * @param req 주문 확정 요청
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_ORDER.PROC_PLACE_ORDER_MAIN", source = "docs/sample/pkg_order.pkb:363-370")
    public int updateOrderMstConfirm(OrderMstConfirmReq req) {
        return orderMstCudMapper.updateOrderMstConfirm(req);
    }

    /**
     * {@code TB_ORDER_MST} 주문 취소 상태 및 메모 갱신.
     *
     * @param req 주문 취소 요청
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_ORDER.PROC_CANCEL_ORDER", source = "docs/sample/pkg_order.pkb:229-233")
    public int updateOrderMstCancel(OrderMstCancelReq req) {
        return orderMstCudMapper.updateOrderMstCancel(req);
    }
}
