package dev.wonsama.dto.settlement;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

import java.math.BigDecimal;

/**
 * 일일 정산 요약 조회 결과 DTO ({@code TB_SETTLE_MST} JOIN {@code TB_CUST}).
 */
@LegacyRef(value = "PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY", source = "docs/sample/pkg_settlement.pkb:101-115")
@LegacyNote("[DDL-INFERRED] %TYPE 실정밀도 확인 필요 (UC-DDL-07)")
public class SettleSummaryRes {

    @LegacyNote("[DDL-INFERRED] SETTLE_DATE VARCHAR2(8) ('YYYYMMDD')")
    private String settleDate;

    private Long custCnt;
    private Long totalOrderCnt;
    private BigDecimal totalGrossAmt;
    private BigDecimal totalDiscAmt;
    private BigDecimal totalTaxAmt;
    private BigDecimal totalNetAmt;
    private BigDecimal vipNetAmt;

    public SettleSummaryRes() {
    }

    public String getSettleDate() {
        return settleDate;
    }

    public void setSettleDate(String settleDate) {
        this.settleDate = settleDate;
    }

    public Long getCustCnt() {
        return custCnt;
    }

    public void setCustCnt(Long custCnt) {
        this.custCnt = custCnt;
    }

    public Long getTotalOrderCnt() {
        return totalOrderCnt;
    }

    public void setTotalOrderCnt(Long totalOrderCnt) {
        this.totalOrderCnt = totalOrderCnt;
    }

    public BigDecimal getTotalGrossAmt() {
        return totalGrossAmt;
    }

    public void setTotalGrossAmt(BigDecimal totalGrossAmt) {
        this.totalGrossAmt = totalGrossAmt;
    }

    public BigDecimal getTotalDiscAmt() {
        return totalDiscAmt;
    }

    public void setTotalDiscAmt(BigDecimal totalDiscAmt) {
        this.totalDiscAmt = totalDiscAmt;
    }

    public BigDecimal getTotalTaxAmt() {
        return totalTaxAmt;
    }

    public void setTotalTaxAmt(BigDecimal totalTaxAmt) {
        this.totalTaxAmt = totalTaxAmt;
    }

    public BigDecimal getTotalNetAmt() {
        return totalNetAmt;
    }

    public void setTotalNetAmt(BigDecimal totalNetAmt) {
        this.totalNetAmt = totalNetAmt;
    }

    public BigDecimal getVipNetAmt() {
        return vipNetAmt;
    }

    public void setVipNetAmt(BigDecimal vipNetAmt) {
        this.vipNetAmt = vipNetAmt;
    }
}
