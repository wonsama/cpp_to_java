package dev.wonsama.dto.settlement;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

/**
 * 일일 정산 요약 조회 조건 DTO.
 */
@LegacyRef(value = "PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY", source = "docs/sample/pkg_settlement.pkb:95-116")
@LegacyNote("[DDL-INFERRED] SETTLE_DATE VARCHAR2(8) ('YYYYMMDD') — NULL 허용 여부 확인 필요 (UC-EXT-06)")
public class SettleSummaryCond {

    @LegacyNote("[DDL-INFERRED] SETTLE_DATE 시작일 VARCHAR2(8)")
    private String fromDate;

    @LegacyNote("[DDL-INFERRED] SETTLE_DATE 종료일 VARCHAR2(8)")
    private String toDate;

    public SettleSummaryCond() {
    }

    public SettleSummaryCond(String fromDate, String toDate) {
        this.fromDate = fromDate;
        this.toDate = toDate;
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
}
