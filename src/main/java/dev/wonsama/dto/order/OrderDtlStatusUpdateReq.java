package dev.wonsama.dto.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

/**
 * {@code TB_ORDER_DTL.LINE_STATUS} 변경 요청 DTO.
 */
@LegacyRef(value = "PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK", source = "docs/sample/pkg_inventory.pkb:141-144")
@LegacyNote("[DDL-INFERRED] TB_ORDER_DTL LINE_STATUS 길이·UPD_DT 유무 확인 필요 (UC-DDL-06)")
public class OrderDtlStatusUpdateReq {

    @LegacyNote("[DDL-INFERRED] ORDER_NO VARCHAR2(20)")
    private String orderNo;

    @LegacyNote("[DDL-INFERRED] LINE_SEQ NUMBER(5,0)")
    private Integer lineSeq;

    @LegacyNote("[DDL-INFERRED] LINE_STATUS VARCHAR2(?) ('ACTIVE'|'CANCELLED')")
    private String lineStatus;

    public OrderDtlStatusUpdateReq() {
    }

    public OrderDtlStatusUpdateReq(String orderNo, Integer lineSeq, String lineStatus) {
        this.orderNo = orderNo;
        this.lineSeq = lineSeq;
        this.lineStatus = lineStatus;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public Integer getLineSeq() {
        return lineSeq;
    }

    public void setLineSeq(Integer lineSeq) {
        this.lineSeq = lineSeq;
    }

    public String getLineStatus() {
        return lineStatus;
    }

    public void setLineStatus(String lineStatus) {
        this.lineStatus = lineStatus;
    }
}
