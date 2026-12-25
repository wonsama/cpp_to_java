package dev.wonsama.service.lv3.inventory;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.order.OrderDtlRes;
import dev.wonsama.dto.order.OrderDtlStatusUpdateReq;
import dev.wonsama.service.lv1.order.OrderDtlSelect;
import dev.wonsama.service.lv1.order.OrderDtlUpdate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 주문 취소 시 활성 라인 재고 복원 3Lv Facade ({@code Call Depth = 2}).
 *
 * <p>AS-IS {@code PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK}의 {@code OUT p_released_cnt} 파라미터를
 * 반환값({@code int})으로 분리하였다. 단방향 호출 규칙에 따라 {@link AdjustStockFacade}(D=1)만 참조한다.
 */
@Service
@LegacyRef(value = "PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK", source = "docs/sample/pkg_inventory.pkb:116-149")
@LegacyNote("[UC-ENV-01] 단방향 호출: D=2 -> AdjustStockFacade(D=1). 주문당 TB_ORDER_DTL 최대 라인 수 확인 필요(대용량 시 [EX-PERF] 검토)")
public class ReleaseOrderStockFacade {

    private static final String LINE_STATUS_CANCELLED = "CANCELLED";

    private final OrderDtlSelect orderDtlSelect;
    private final OrderDtlUpdate orderDtlUpdate;
    private final AdjustStockFacade adjustStockFacade;

    public ReleaseOrderStockFacade(OrderDtlSelect orderDtlSelect,
                                   OrderDtlUpdate orderDtlUpdate,
                                   AdjustStockFacade adjustStockFacade) {
        this.orderDtlSelect = orderDtlSelect;
        this.orderDtlUpdate = orderDtlUpdate;
        this.adjustStockFacade = adjustStockFacade;
    }

    /**
     * 주문번호 기준 {@code 'ACTIVE'} 상태 라인들의 재고를 복원하고 상태를 {@code 'CANCELLED'}로 변경한다.
     *
     * <p>PL/SQL {@code OUT p_released_cnt}는 처리 건수 반환값으로 분리하였다.
     *
     * @param orderNo 주문번호
     * @return 복원 및 취소 처리된 주문 상세 라인 건수 ({@code p_released_cnt})
     */
    @Transactional
    @LegacyRef(value = "PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK", source = "docs/sample/pkg_inventory.pkb:116-149")
    public int releaseOrderStock(String orderNo) {
        List<OrderDtlRes> activeLines = orderDtlSelect.selectListActiveOrderDtls(orderNo);
        if (activeLines == null || activeLines.isEmpty()) {
            return 0;
        }

        int releasedCnt = 0;
        for (OrderDtlRes line : activeLines) {
            adjustStockFacade.adjustStock(
                    line.getItemCd(),
                    orderNo,
                    "RELEASE",
                    line.getOrderQty(),
                    "Order cancel line=" + line.getLineSeq()
            );

            orderDtlUpdate.updateOrderDtlStatus(
                    new OrderDtlStatusUpdateReq(orderNo, line.getLineSeq(), LINE_STATUS_CANCELLED)
            );
            releasedCnt++;
        }

        return releasedCnt;
    }
}
