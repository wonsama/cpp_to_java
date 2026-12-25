package dev.wonsama.dto.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

import java.math.BigDecimal;
import java.util.Date;

/**
 * {@code TB_ORDER_MST} 단건 조회 결과 DTO.
 */
@LegacyRef(value = "PKG_ORDER.PROC_CANCEL_ORDER", source = "docs/sample/pkg_order.pkb:217-221")
@LegacyNote("[DDL-INFERRED] TB_ORDER_MST 컬럼 길이·NULLABLE·인덱스 확인 필요 (UC-DDL-05)")
public class OrderMstRes {

    @LegacyNote("[DDL-INFERRED] ORDER_NO VARCHAR2(20) (PK 후보)")
    private String orderNo;

    @LegacyNote("[DDL-INFERRED] CUST_ID VARCHAR2(20)")
    private String custId;

    @LegacyNote("[DDL-INFERRED] ORDER_DATE VARCHAR2(8) ('YYYYMMDD')")
    private String orderDate;

    @LegacyNote("[DDL-INFERRED] ORDER_STATUS VARCHAR2(15) ('CREATED'|'CONFIRMED'|'CANCELLED')")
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

    @LegacyNote("[DDL-INFERRED] REG_DT DATE(SYSDATE) — java.util.Date + jdbcType=TIMESTAMP")
    private Date regDt;

    @LegacyNote("[DDL-INFERRED] UPD_DT DATE(SYSDATE) — java.util.Date + jdbcType=TIMESTAMP")
    private Date updDt;

    public OrderMstRes() {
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

    public Date getRegDt() {
        return regDt;
    }

    public void setRegDt(Date regDt) {
        this.regDt = regDt;
    }

    public Date getUpdDt() {
        return updDt;
    }

    public void setUpdDt(Date updDt) {
        this.updDt = updDt;
    }
}
