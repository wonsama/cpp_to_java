package dev.wonsama.dto.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

import java.math.BigDecimal;

/**
 * {@code TB_ORDER_MST} 주문 마스터 등록 요청 DTO.
 */
@LegacyRef(value = "PKG_ORDER.PROC_PLACE_ORDER_MAIN", source = "docs/sample/pkg_order.pkb:307-314")
@LegacyNote("[DDL-INFERRED] TB_ORDER_MST 컬럼 길이·NULLABLE 확인 필요 (UC-DDL-05)")
public class OrderMstInsertReq {

    @LegacyNote("[DDL-INFERRED] ORDER_NO VARCHAR2(20)")
    private String orderNo;

    @LegacyNote("[DDL-INFERRED] CUST_ID VARCHAR2(20)")
    private String custId;

    @LegacyNote("[DDL-INFERRED] ORDER_DATE VARCHAR2(8) ('YYYYMMDD')")
    private String orderDate;

    @LegacyNote("[DDL-INFERRED] ORDER_STATUS VARCHAR2(15)")
    private String orderStatus;

    @LegacyNote("[DDL-INFERRED] GROSS_AMT NUMBER(15,2)")
    private BigDecimal grossAmt;

    @LegacyNote("[DDL-INFERRED] DISCOUNT_AMT NUMBER(15,2)")
    private BigDecimal discountAmt;

    @LegacyNote("[DDL-INFERRED] TAX_AMT NUMBER(15,2)")
    private BigDecimal taxAmt;

    @LegacyNote("[DDL-INFERRED] NET_AMT NUMBER(15,2)")
    private BigDecimal netAmt;

    @LegacyNote("[DDL-INFERRED] MEMO VARCHAR2(400) — NULLABLE 확인 필요")
    private String memo;

    public OrderMstInsertReq() {
    }

    public OrderMstInsertReq(String orderNo, String custId, String orderDate, String orderStatus,
                             BigDecimal grossAmt, BigDecimal discountAmt, BigDecimal taxAmt,
                             BigDecimal netAmt, String memo) {
        this.orderNo = orderNo;
        this.custId = custId;
        this.orderDate = orderDate;
        this.orderStatus = orderStatus;
        this.grossAmt = grossAmt;
        this.discountAmt = discountAmt;
        this.taxAmt = taxAmt;
        this.netAmt = netAmt;
        this.memo = memo;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public String getCustId() {
        return custId;
    }

    public void setCustId(String custId) {
        this.custId = custId;
    }

    public String getOrderDate() {
        return orderDate;
    }

    public void setOrderDate(String orderDate) {
        this.orderDate = orderDate;
    }

    public String getOrderStatus() {
        return orderStatus;
    }

    public void setOrderStatus(String orderStatus) {
        this.orderStatus = orderStatus;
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

    public String getMemo() {
        return memo;
    }

    public void setMemo(String memo) {
        this.memo = memo;
    }
}
