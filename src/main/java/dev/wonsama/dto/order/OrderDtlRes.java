package dev.wonsama.dto.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

import java.math.BigDecimal;
import java.util.Date;

/**
 * {@code TB_ORDER_DTL} 조회 결과 DTO.
 */
@LegacyRef(value = "PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK", source = "docs/sample/pkg_inventory.pkb:120-125")
@LegacyNote("[DDL-INFERRED] TB_ORDER_DTL LINE_STATUS 길이·UPD_DT 유무·복합 PK 확인 필요 (UC-DDL-06)")
public class OrderDtlRes {

    @LegacyNote("[DDL-INFERRED] ORDER_NO VARCHAR2(20) (복합 PK)")
    private String orderNo;

    @LegacyNote("[DDL-INFERRED] LINE_SEQ NUMBER(5,0) (복합 PK)")
    private Integer lineSeq;

    @LegacyNote("[DDL-INFERRED] ITEM_CD VARCHAR2(20)")
    private String itemCd;

    @LegacyNote("[DDL-INFERRED] ORDER_QTY NUMBER(12,0)")
    private Long orderQty;

    @LegacyNote("[DDL-INFERRED] UNIT_PRICE NUMBER(15,2)")
    private BigDecimal unitPrice;

    @LegacyNote("[DDL-INFERRED] DISCOUNT_RATE NUMBER(5,4)")
    private BigDecimal discountRate;

    @LegacyNote("[DDL-INFERRED] LINE_GROSS_AMT NUMBER(15,2)")
    private BigDecimal lineGrossAmt;

    @LegacyNote("[DDL-INFERRED] LINE_DISC_AMT NUMBER(15,2)")
    private BigDecimal lineDiscAmt;

    @LegacyNote("[DDL-INFERRED] LINE_TAX_AMT NUMBER(15,2)")
    private BigDecimal lineTaxAmt;

    @LegacyNote("[DDL-INFERRED] LINE_NET_AMT NUMBER(15,2)")
    private BigDecimal lineNetAmt;

    @LegacyNote("[DDL-INFERRED] LINE_STATUS VARCHAR2(?) ('ACTIVE'|'CANCELLED')")
    private String lineStatus;

    @LegacyNote("[DDL-INFERRED] REG_DT DATE(SYSDATE) — java.util.Date + jdbcType=TIMESTAMP")
    private Date regDt;

    public OrderDtlRes() {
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

    public String getItemCd() {
        return itemCd;
    }

    public void setItemCd(String itemCd) {
        this.itemCd = itemCd;
    }

    public Long getOrderQty() {
        return orderQty;
    }

    public void setOrderQty(Long orderQty) {
        this.orderQty = orderQty;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public BigDecimal getDiscountRate() {
        return discountRate;
    }

    public void setDiscountRate(BigDecimal discountRate) {
        this.discountRate = discountRate;
    }

    public BigDecimal getLineGrossAmt() {
        return lineGrossAmt;
    }

    public void setLineGrossAmt(BigDecimal lineGrossAmt) {
        this.lineGrossAmt = lineGrossAmt;
    }

    public BigDecimal getLineDiscAmt() {
        return lineDiscAmt;
    }

    public void setLineDiscAmt(BigDecimal lineDiscAmt) {
        this.lineDiscAmt = lineDiscAmt;
    }

    public BigDecimal getLineTaxAmt() {
        return lineTaxAmt;
    }

    public void setLineTaxAmt(BigDecimal lineTaxAmt) {
        this.lineTaxAmt = lineTaxAmt;
    }

    public BigDecimal getLineNetAmt() {
        return lineNetAmt;
    }

    public void setLineNetAmt(BigDecimal lineNetAmt) {
        this.lineNetAmt = lineNetAmt;
    }

    public String getLineStatus() {
        return lineStatus;
    }

    public void setLineStatus(String lineStatus) {
        this.lineStatus = lineStatus;
    }

    public Date getRegDt() {
        return regDt;
    }

    public void setRegDt(Date regDt) {
        this.regDt = regDt;
    }
}
