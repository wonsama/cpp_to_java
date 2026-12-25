package dev.wonsama.dto.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

import java.math.BigDecimal;

/**
 * {@code TB_CUST.BALANCE_AMT} 증감 변경 요청 DTO.
 */
@LegacyRef(value = "PKG_ORDER.PROC_PLACE_ORDER_MAIN", source = "docs/sample/pkg_order.pkb:372-375")
@LegacyNote("[DDL-INFERRED] CUST_ID VARCHAR2(20), BALANCE_AMT NUMBER(15,2) 확인 필요 (UC-DDL-02)")
public class CustBalanceUpdateReq {

    @LegacyNote("[DDL-INFERRED] CUST_ID VARCHAR2(20)")
    private String custId;

    @LegacyNote("[DDL-INFERRED] 증감 대상 금액 NUMBER(15,2)")
    private BigDecimal amount;

    public CustBalanceUpdateReq() {
    }

    public CustBalanceUpdateReq(String custId, BigDecimal amount) {
        this.custId = custId;
        this.amount = amount;
    }

    public String getCustId() {
        return custId;
    }

    public void setCustId(String custId) {
        this.custId = custId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }
}
