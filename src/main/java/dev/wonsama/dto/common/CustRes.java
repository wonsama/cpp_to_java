package dev.wonsama.dto.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

import java.math.BigDecimal;
import java.util.Date;

/**
 * {@code TB_CUST} 단건 조회 결과 DTO.
 *
 * <p>DDL 미제공 상태에서 DML 단서를 기반으로 역추론하였다.
 */
@LegacyRef(value = "PKG_ORDER.PROC_VALIDATE_ORDER_CREDIT", source = "docs/sample/pkg_order.pkb:36-39")
@LegacyNote("[DDL-INFERRED] TB_CUST CUST_NAME 길이·REG_DT 유무·NULLABLE·CHECK 제약 확인 필요 (UC-DDL-02)")
public class CustRes {

    @LegacyNote("[DDL-INFERRED] CUST_ID VARCHAR2(20) (PK 후보)")
    private String custId;

    @LegacyNote("[DDL-INFERRED] CUST_NAME VARCHAR2(?) — 정확한 길이 확인 필요")
    private String custName;

    @LegacyNote("[DDL-INFERRED] CUST_GRADE VARCHAR2(10) ('VIP'|'GOLD'|'SILVER'|'BRONZE')")
    private String custGrade;

    @LegacyNote("[DDL-INFERRED] CUST_STATUS VARCHAR2(10) ('ACTIVE')")
    private String custStatus;

    @LegacyNote("[DDL-INFERRED] CREDIT_LIMIT NUMBER(15,2)")
    private BigDecimal creditLimit;

    @LegacyNote("[DDL-INFERRED] BALANCE_AMT NUMBER(15,2)")
    private BigDecimal balanceAmt;

    @LegacyNote("[DDL-INFERRED] UPD_DT DATE(SYSDATE) — ojdbc6/9i 호환을 위해 java.util.Date + jdbcType=TIMESTAMP 사용")
    private Date updDt;

    public CustRes() {
    }

    public String getCustId() {
        return custId;
    }

    public void setCustId(String custId) {
        this.custId = custId;
    }

    public String getCustName() {
        return custName;
    }

    public void setCustName(String custName) {
        this.custName = custName;
    }

    public String getCustGrade() {
        return custGrade;
    }

    public void setCustGrade(String custGrade) {
        this.custGrade = custGrade;
    }

    public String getCustStatus() {
        return custStatus;
    }

    public void setCustStatus(String custStatus) {
        this.custStatus = custStatus;
    }

    public BigDecimal getCreditLimit() {
        return creditLimit;
    }

    public void setCreditLimit(BigDecimal creditLimit) {
        this.creditLimit = creditLimit;
    }

    public BigDecimal getBalanceAmt() {
        return balanceAmt;
    }

    public void setBalanceAmt(BigDecimal balanceAmt) {
        this.balanceAmt = balanceAmt;
    }

    public Date getUpdDt() {
        return updDt;
    }

    public void setUpdDt(Date updDt) {
        this.updDt = updDt;
    }
}
