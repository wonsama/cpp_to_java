package dev.wonsama.dto.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

import java.math.BigDecimal;

/**
 * 일자별 고객 주문 집계 조회 결과 DTO ({@code TB_ORDER_MST} GROUP BY {@code CUST_ID}).
 */
@LegacyRef(value = "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY", source = "docs/sample/pkg_settlement.pkb:9-19")
@LegacyNote("[DDL-INFERRED] %TYPE 실정밀도 확인 필요 (UC-DDL-07)")
public class DailyOrderAggRes {

    @LegacyNote("[DDL-INFERRED] CUST_ID VARCHAR2(20)")
    private String custId;

    @LegacyNote("[DDL-INFERRED] ORDER_CNT NUMBER")
    private Long orderCnt;

    @LegacyNote("[DDL-INFERRED] GROSS_AMT NUMBER(15,2)")
    private BigDecimal grossAmt;

    @LegacyNote("[DDL-INFERRED] DISCOUNT_AMT NUMBER(15,2)")
    private BigDecimal discountAmt;

    @LegacyNote("[DDL-INFERRED] TAX_AMT NUMBER(15,2)")
    private BigDecimal taxAmt;

    @LegacyNote("[DDL-INFERRED] NET_AMT NUMBER(15,2)")
    private BigDecimal netAmt;

    public DailyOrderAggRes() {
    }

    public String getCustId() {
        return custId;
    }

    public void setCustId(String custId) {
        this.custId = custId;
    }

    public Long getOrderCnt() {
        return orderCnt;
    }

    public void setOrderCnt(Long orderCnt) {
        this.orderCnt = orderCnt;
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
