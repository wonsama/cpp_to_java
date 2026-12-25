package dev.wonsama.service.lv1.order;

import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.order.OrderDtlRes;
import dev.wonsama.mapper.order.OrderDtlReadMapper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * {@code TB_ORDER_DTL} 조회 전담 1Lv Service.
 */
@Service
@LegacyRef(value = "PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK", source = "docs/sample/pkg_inventory.pkb:120-125")
public class OrderDtlSelect {

    private final OrderDtlReadMapper orderDtlReadMapper;

    public OrderDtlSelect(OrderDtlReadMapper orderDtlReadMapper) {
        this.orderDtlReadMapper = orderDtlReadMapper;
    }

    /**
     * 주문번호 기준 {@code 'ACTIVE'} 상태 상세 라인 목록 조회.
     *
     * @param orderNo 주문번호
     * @return 활성 주문 상세 목록
     */
    @LegacyRef(value = "PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK", source = "docs/sample/pkg_inventory.pkb:120-125")
    public List<OrderDtlRes> selectListActiveOrderDtls(String orderNo) {
        return orderDtlReadMapper.selectListActiveOrderDtls(orderNo);
    }
}
