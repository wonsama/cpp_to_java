package dev.wonsama.service.lv2.settlement;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.settlement.SettleSummaryCond;
import dev.wonsama.dto.settlement.SettleSummaryRes;
import dev.wonsama.service.lv1.settlement.SettleMstSelect;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 일일 정산 요약 조회 Leaf 2Lv Service.
 *
 * <p>AS-IS {@code PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY}의 {@code OUT SYS_REFCURSOR}를 제거하고
 * 1Lv {@link SettleMstSelect#selectListSettleSummary(SettleSummaryCond)} 결과를 {@link List}로 반환한다.
 */
@Service
@LegacyRef(value = "PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY", source = "docs/sample/pkg_settlement.pkb:95-116")
@LegacyNote("확인 필요 (외부 호출 여부 미확정 — UC-EXT-06) / [DDL-INFERRED] TB_SETTLE_MST %TYPE 실정밀도 확인 필요 (UC-DDL-07)")
public class GetSettleSummaryProcedure {

    private final SettleMstSelect settleMstSelect;

    public GetSettleSummaryProcedure(SettleMstSelect settleMstSelect) {
        this.settleMstSelect = settleMstSelect;
    }

    /**
     * 조회 기간 기준 일자별 정산 요약 목록을 반환한다.
     *
     * @param fromDate 시작 정산일자 ({@code YYYYMMDD})
     * @param toDate   종료 정산일자 ({@code YYYYMMDD})
     * @return 일자별 정산 요약 목록 ({@code SETTLE_DATE DESC})
     */
    @LegacyRef(value = "PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY", source = "docs/sample/pkg_settlement.pkb:95-116")
    public List<SettleSummaryRes> getSettleSummary(String fromDate, String toDate) {
        return settleMstSelect.selectListSettleSummary(new SettleSummaryCond(fromDate, toDate));
    }
}
