package dev.wonsama.dto.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

import java.math.BigDecimal;

/**
 * {@code TB_ORDER_MST} 주문 확정 갱신 요청 DTO.
 */
@LegacyRef(value = "PKG_ORDER.PROC_PLACE_ORDER_MAIN", source = "docs/sample/pkg_order.pkb:363-370")
@LegacyNote("[DDL-INFERRED] TB_ORDER_MST 금액 컬럼 NUMBER(15,2) 확인 필요 (UC-DDL-05)")
public class OrderMstConfirmReq {

    @LegacyNote("[DDL-INFERRED] ORDER_NO VARCHAR2(20)")
    private String orderNo;

    @LegacyNote("[DDL-INFERRED] GROSS_AMT NUMBER(15,2)")
    private BigDecimal grossAmt;

    @LegacyNote("[DDL-INFERRED] DISCOUNT_AMT NUMBER(15,2)")
    private BigDecimal discountAmt;

    @LegacyNote("[DDL-INFERRED] TAX_AMT NUMBER(15,2)")
    private BigDecimal taxAmt;

    @LegacyNote("[DDL-INFERRED] NET_AMT NUMBER(15,2)")
    private BigDecimal netAmt;

    public OrderMstConfirmReq() {
    }

    public OrderMstConfirmReq(String orderNo, BigDecimal grossAmt, BigDecimal discountAmt,
                              BigDecimal taxAmt, BigDecimal netAmt) {
        this.orderNo = orderNo;
        this.grossAmt = grossAmt;
        this.discountAmt = discountAmt;
        this.taxAmt = taxAmt;
        this.netAmt = netAmt;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public BigDecimal getGrossAmt() {
        return grossAmt;
    }

    public void setGrossAmt(BigDecimal grossAmt) {
        this.grossAmt = grossAmt;
    }

    public BigDecimal getDiscountAmt() {
        return discountAmt;
    }

    public void setDiscountAmt(BigDecimal discountAmt) {
        this.discountAmt = discountAmt;
    }

    public BigDecimal getTaxAmt() {
        return taxAmt;
    }

    public void setTaxAmt(BigDecimal taxAmt) {
        this.taxAmt = taxAmt;
    }

    public BigDecimal getNetAmt() {
        return netAmt;
    }

    public void setNetAmt(BigDecimal netAmt) {
        this.netAmt = netAmt;
    }
}
