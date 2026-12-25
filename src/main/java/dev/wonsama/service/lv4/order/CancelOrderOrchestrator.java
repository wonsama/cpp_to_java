package dev.wonsama.service.lv4.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.common.exception.OraApplicationException;
import dev.wonsama.dto.common.CustBalanceUpdateReq;
import dev.wonsama.dto.order.OrderMstCancelReq;
import dev.wonsama.dto.order.OrderMstRes;
import dev.wonsama.service.lv1.common.CustUpdate;
import dev.wonsama.service.lv1.order.OrderMstSelect;
import dev.wonsama.service.lv1.order.OrderMstUpdate;
import dev.wonsama.service.lv2.common.WriteAuditLogProcedure;
import dev.wonsama.service.lv3.inventory.ReleaseOrderStockFacade;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 주문 취소 최종 조율 4Lv Orchestrator.
 *
 * <p>AS-IS {@code PKG_ORDER.PROC_CANCEL_ORDER}의 C++ 진입점 시나리오를 조율하며,
 * {@code OUT p_released_cnt}, {@code OUT p_refund_amt} 파라미터를 {@link CancelOrderResult}로 분리하였다.
 */
@Service
@LegacyRef(value = "PKG_ORDER.PROC_CANCEL_ORDER", source = "docs/sample/pkg_order.pkb:204-253")
@LegacyNote("[DDL-INFERRED] [UC-EXT-04] TB_ORDER_MST·TB_CUST 컬럼 길이·NULLABLE 확인 필요 (UC-DDL-02, UC-DDL-05). "
        + "외부 호출 위치 및 중복 취소 오류코드(-20220) 처리 계약 확인 필요")
public class CancelOrderOrchestrator {

    private static final String LEGACY_PKG_NAME = "PKG_ORDER";
    private static final String LEGACY_PROC_NAME = "PROC_CANCEL_ORDER";
    private static final String LEGACY_REF = LEGACY_PKG_NAME + "." + LEGACY_PROC_NAME;
    private static final String STATUS_CANCELLED = "CANCELLED";

    private final OrderMstSelect orderMstSelect;
    private final ReleaseOrderStockFacade releaseOrderStockFacade;
    private final OrderMstUpdate orderMstUpdate;
    private final CustUpdate custUpdate;
    private final WriteAuditLogProcedure writeAuditLogProcedure;

    public CancelOrderOrchestrator(OrderMstSelect orderMstSelect,
                                   ReleaseOrderStockFacade releaseOrderStockFacade,
                                   OrderMstUpdate orderMstUpdate,
                                   CustUpdate custUpdate,
                                   WriteAuditLogProcedure writeAuditLogProcedure) {
        this.orderMstSelect = orderMstSelect;
        this.releaseOrderStockFacade = releaseOrderStockFacade;
        this.orderMstUpdate = orderMstUpdate;
        this.custUpdate = custUpdate;
        this.writeAuditLogProcedure = writeAuditLogProcedure;
    }

    /**
     * 주문을 잠금 조회 후 재고 복원, 주문 취소 상태/메모 갱신, 고객 여신 잔액 차감(0 하한),
     * 독립 감사 로그 기록까지 단일 트랜잭션으로 수행한다.
     *
     * @param orderNo 주문번호
     * @param reason  취소 사유 (nullable, 미지정 시 {@code '-' } 병합)
     * @return 복원 라인 건수 및 환불(잔액 차감) 금액 ({@link CancelOrderResult})
     * @throws OraApplicationException 주문 미존재({@code -20221}), 이미 취소된 주문({@code -20220})
     */
    @Transactional
    @LegacyRef(value = "PKG_ORDER.PROC_CANCEL_ORDER", source = "docs/sample/pkg_order.pkb:204-253")
    @LegacyNote("최종 @Transactional 진입점. MEMO 병합 및 400자 절삭은 OrderMstCudMapper.xml(updateOrderMstCancel) SQL에서 수행")
    public CancelOrderResult cancelOrder(String orderNo, String reason) {
        OrderMstRes order = orderMstSelect.selectOneOrderMstForUpdate(orderNo);
        if (order == null) {
            throw new OraApplicationException(-20221, "Order not found: " + orderNo, LEGACY_REF);
        }

        if (STATUS_CANCELLED.equals(order.getOrderStatus())) {
            throw new OraApplicationException(-20220, "Order already cancelled: " + orderNo, LEGACY_REF);
        }

        int releasedCnt = releaseOrderStockFacade.releaseOrderStock(orderNo);

        orderMstUpdate.updateOrderMstCancel(new OrderMstCancelReq(orderNo, reason));

        BigDecimal refundAmt = order.getNetAmt() != null ? order.getNetAmt() : BigDecimal.ZERO;
        custUpdate.updateCustBalanceSubtractFloorZero(new CustBalanceUpdateReq(order.getCustId(), refundAmt));

        writeAuditLogProcedure.writeAuditLog(
                LEGACY_PKG_NAME,
                LEGACY_PROC_NAME,
                "INFO",
                0,
                orderNo,
                "Order cancelled. releasedLines=" + releasedCnt + ", refund=" + refundAmt
        );

        return new CancelOrderResult(releasedCnt, refundAmt);
    }

    /**
     * {@code PROC_CANCEL_ORDER}의 {@code OUT p_released_cnt}, {@code OUT p_refund_amt} 분리 반환 객체.
     */
    public static final class CancelOrderResult {

        private final int releasedCnt;
        private final BigDecimal refundAmt;

        public CancelOrderResult(int releasedCnt, BigDecimal refundAmt) {
            this.releasedCnt = releasedCnt;
            this.refundAmt = refundAmt;
        }

        public int getReleasedCnt() {
            return releasedCnt;
        }

        public BigDecimal getRefundAmt() {
            return refundAmt;
        }
    }
}
