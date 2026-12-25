package dev.wonsama.service.lv1.settlement;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.settlement.SettleSummaryCond;
import dev.wonsama.dto.settlement.SettleSummaryRes;
import dev.wonsama.mapper.settlement.SettleMstReadMapper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * {@code TB_SETTLE_MST} 조회 전담 1Lv Service.
 */
@Service
@LegacyRef(value = "PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY", source = "docs/sample/pkg_settlement.pkb:95-116")
public class SettleMstSelect {

    private final SettleMstReadMapper settleMstReadMapper;

    public SettleMstSelect(SettleMstReadMapper settleMstReadMapper) {
        this.settleMstReadMapper = settleMstReadMapper;
    }

    /**
     * {@code SEQ_SETTLE_NO.NEXTVAL} 채번.
     *
     * @return 다음 정산번호 시퀀스 값
     */
    @LegacyRef(value = "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY", source = "docs/sample/pkg_settlement.pkb:59-61")
    @LegacyNote("[EX-DBFUNC] SEQ_SETTLE_NO.NEXTVAL 비-CALLABLE 래핑")
    public Long selectOneNextSettleNo() {
        return settleMstReadMapper.selectOneNextSettleNo();
    }

    /**
     * 기간별 일일 정산 요약 집계 조회.
     *
     * @param cond 조회 기간 조건
     * @return 일자별 정산 요약 목록
     */
    @LegacyRef(value = "PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY", source = "docs/sample/pkg_settlement.pkb:95-116")
    public List<SettleSummaryRes> selectListSettleSummary(SettleSummaryCond cond) {
        return settleMstReadMapper.selectListSettleSummary(cond);
    }
}
