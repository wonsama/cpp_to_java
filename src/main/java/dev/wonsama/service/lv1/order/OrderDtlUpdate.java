package dev.wonsama.service.lv1.order;

import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.order.OrderDtlInsertReq;
import dev.wonsama.dto.order.OrderDtlStatusUpdateReq;
import dev.wonsama.mapper.order.OrderDtlCudMapper;
import org.springframework.stereotype.Service;

/**
 * {@code TB_ORDER_DTL} 변경 전담 1Lv Service.
 */
@Service
@LegacyRef(value = "PKG_ORDER.PROC_CREATE_ORDER_ITEM", source = "docs/sample/pkg_order.pkb:182-188")
public class OrderDtlUpdate {

    private final OrderDtlCudMapper orderDtlCudMapper;

    public OrderDtlUpdate(OrderDtlCudMapper orderDtlCudMapper) {
        this.orderDtlCudMapper = orderDtlCudMapper;
    }

    /**
     * {@code TB_ORDER_DTL} 단건 등록.
     *
     * @param req 주문 상세 등록 요청
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_ORDER.PROC_CREATE_ORDER_ITEM", source = "docs/sample/pkg_order.pkb:182-188")
    public int insertOrderDtl(OrderDtlInsertReq req) {
        return orderDtlCudMapper.insertOrderDtl(req);
    }

    /**
     * {@code TB_ORDER_DTL} 주문 상세 상태 갱신.
     *
     * @param req 주문번호, 라인 순번, 변경 상태
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK", source = "docs/sample/pkg_inventory.pkb:141-144")
    public int updateOrderDtlStatus(OrderDtlStatusUpdateReq req) {
        return orderDtlCudMapper.updateOrderDtlStatus(req);
    }
}
