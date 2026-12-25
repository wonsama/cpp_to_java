package dev.wonsama.dto.settlement;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

import java.math.BigDecimal;

/**
 * {@code TB_SETTLE_MST} 등록/갱신/병합(Upsert) 요청 DTO.
 */
@LegacyRef(value = "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY", source = "docs/sample/pkg_settlement.pkb:46-70")
@LegacyNote("[DDL-INFERRED] TB_SETTLE_MST %TYPE 실정밀도·SETTLE_STATUS 길이·SETTLE_NO UK 제약 확인 필요 (UC-DDL-07)")
public class SettleMstSaveReq {

    @LegacyNote("[DDL-INFERRED] SETTLE_DATE VARCHAR2(8) ('YYYYMMDD', 복합 PK)")
    private String settleDate;

    @LegacyNote("[DDL-INFERRED] CUST_ID %TYPE (복합 PK)")
    private String custId;

    @LegacyNote("[DDL-INFERRED] SETTLE_NO VARCHAR2(20) ('STL'+YYYYMMDD+6자리, UK 후보 — INSERT 시 필수)")
    private String settleNo;

    @LegacyNote("[DDL-INFERRED] ORDER_CNT %TYPE")
    private Long orderCnt;

    @LegacyNote("[DDL-INFERRED] GROSS_AMT %TYPE (NUMBER(15,2) 추정)")
    private BigDecimal grossAmt;

    @LegacyNote("[DDL-INFERRED] DISCOUNT_AMT %TYPE (NUMBER(15,2) 추정)")
    private BigDecimal discountAmt;

    @LegacyNote("[DDL-INFERRED] TAX_AMT %TYPE (NUMBER(15,2) 추정)")
    private BigDecimal taxAmt;

    @LegacyNote("[DDL-INFERRED] NET_AMT %TYPE (NUMBER(15,2) 추정)")
    private BigDecimal netAmt;

    @LegacyNote("[DDL-INFERRED] SETTLE_STATUS VARCHAR2(?) ('DONE')")
    private String settleStatus;

    public SettleMstSaveReq() {
    }

    public SettleMstSaveReq(String settleDate, String custId, String settleNo, Long orderCnt,
                            BigDecimal grossAmt, BigDecimal discountAmt, BigDecimal taxAmt,
                            BigDecimal netAmt, String settleStatus) {
        this.settleDate = settleDate;
        this.custId = custId;
        this.settleNo = settleNo;
        this.orderCnt = orderCnt;
        this.grossAmt = grossAmt;
        this.discountAmt = discountAmt;
        this.taxAmt = taxAmt;
        this.netAmt = netAmt;
        this.settleStatus = settleStatus;
    }

    public String getSettleDate() {
        return settleDate;
    }

    public void setSettleDate(String settleDate) {
        this.settleDate = settleDate;
    }

    public String getCustId() {
        return custId;
    }

    public void setCustId(String custId) {
        this.custId = custId;
    }

    public String getSettleNo() {
        return settleNo;
    }

    public void setSettleNo(String settleNo) {
        this.settleNo = settleNo;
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

    public String getSettleStatus() {
        return settleStatus;
    }

    public void setSettleStatus(String settleStatus) {
        this.settleStatus = settleStatus;
    }
}
