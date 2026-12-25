package dev.wonsama.dto.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

/**
 * {@code TB_ORDER_MST} 주문 취소 갱신 요청 DTO.
 */
@LegacyRef(value = "PKG_ORDER.PROC_CANCEL_ORDER", source = "docs/sample/pkg_order.pkb:229-233")
@LegacyNote("[DDL-INFERRED] TB_ORDER_MST ORDER_NO·MEMO 길이 확인 필요 (UC-DDL-05)")
public class OrderMstCancelReq {

    @LegacyNote("[DDL-INFERRED] ORDER_NO VARCHAR2(20)")
    private String orderNo;

    @LegacyNote("[DDL-INFERRED] 취소 사유 (MEMO에 ' [CANCEL:...]' 형식으로 SUBSTR 400자 내 병합)")
    private String reason;

    public OrderMstCancelReq() {
    }

    public OrderMstCancelReq(String orderNo, String reason) {
        this.orderNo = orderNo;
        this.reason = reason;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
