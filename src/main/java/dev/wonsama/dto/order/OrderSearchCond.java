package dev.wonsama.dto.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

import java.math.BigDecimal;

/**
 * 주문 목록 동적 조회 조건 DTO ({@code TB_ORDER_MST} + {@code TB_CUST}).
 */
@LegacyRef(value = "PKG_ORDER.PROC_GET_ORDER_LIST", source = "docs/sample/pkg_order.pkb:60-144")
@LegacyNote("[EX-DYN] 동적 SQL → MyBatis <where>/<if> 정적화 + Oracle 9i 2중 ROWNUM 페이징")
public class OrderSearchCond {

    @LegacyNote("[DDL-INFERRED] CUST_ID VARCHAR2(20)")
    private String custId;

    @LegacyNote("[DDL-INFERRED] ORDER_STATUS VARCHAR2(15)")
    private String orderStatus;

    @LegacyNote("[DDL-INFERRED] ORDER_DATE 시작일 VARCHAR2(8) ('YYYYMMDD')")
    private String fromDate;

    @LegacyNote("[DDL-INFERRED] ORDER_DATE 종료일 VARCHAR2(8) ('YYYYMMDD')")
    private String toDate;

    @LegacyNote("[DDL-INFERRED] NET_AMT 하한 NUMBER(15,2)")
    private BigDecimal minNetAmt;

    private Integer startRowNum;
    private Integer endRowNum;

    public OrderSearchCond() {
    }

    public String getCustId() {
        return custId;
    }

    public void setCustId(String custId) {
        this.custId = custId;
    }

    public String getOrderStatus() {
        return orderStatus;
    }

    public void setOrderStatus(String orderStatus) {
        this.orderStatus = orderStatus;
    }

    public String getFromDate() {
        return fromDate;
    }

    public void setFromDate(String fromDate) {
        this.fromDate = fromDate;
    }

    public String getToDate() {
        return toDate;
    }

    public void setToDate(String toDate) {
        this.toDate = toDate;
    }

    public BigDecimal getMinNetAmt() {
        return minNetAmt;
    }

    public void setMinNetAmt(BigDecimal minNetAmt) {
        this.minNetAmt = minNetAmt;
    }

    public Integer getStartRowNum() {
        return startRowNum;
    }

    public void setStartRowNum(Integer startRowNum) {
        this.startRowNum = startRowNum;
    }

    public Integer getEndRowNum() {
        return endRowNum;
    }

    public void setEndRowNum(Integer endRowNum) {
        this.endRowNum = endRowNum;
    }
}
