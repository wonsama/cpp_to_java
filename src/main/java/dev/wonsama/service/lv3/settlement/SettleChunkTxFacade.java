package dev.wonsama.service.lv3.settlement;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.common.exception.OraOthersException;
import dev.wonsama.dto.order.DailyOrderAggRes;
import dev.wonsama.dto.settlement.SettleMstSaveReq;
import dev.wonsama.service.lv1.settlement.SettleMstSelect;
import dev.wonsama.service.lv1.settlement.SettleMstUpdate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * 일일 정산 청크(최대 500건) 독립 트랜잭션 Upsert Helper Facade ({@code Call Depth = 0}).
 *
 * <p>AS-IS {@code PKG_SETTLEMENT.PROC_AGG_CUST_DAILY}의 루프 내 {@code COMMIT}을
 * self-invocation 없이 별도 Spring Bean + {@link Propagation#REQUIRES_NEW}로 분리한다.
 */
@Service
@LegacyRef(value = "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY", source = "docs/sample/pkg_settlement.pkb:45-77")
@LegacyNote("[EX-TX] [EX-PERF] [EX-DBFUNC] [DDL-INFERRED] 루프 내 청크 COMMIT -> 별도 Spring Bean REQUIRES_NEW 분리(self-invocation 금지). "
        + "update 0건 시에만 SEQ_SETTLE_NO.NEXTVAL 채번 후 insert(SQL%BULK_ROWCOUNT=0 동등, 시퀀스 낭비 방지). "
        + "TB_SETTLE_MST %TYPE 정밀도 및 SEQ_SETTLE_NO 6자리 초과 동작 확인 필요 (UC-DDL-07, UC-DDL-08)")
public class SettleChunkTxFacade {

    private static final String LEGACY_REF = "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY";
    private static final String SETTLE_NO_PREFIX = "STL";
    private static final String SETTLE_STATUS_DONE = "DONE";

    private final SettleMstSelect settleMstSelect;
    private final SettleMstUpdate settleMstUpdate;

    public SettleChunkTxFacade(SettleMstSelect settleMstSelect, SettleMstUpdate settleMstUpdate) {
        this.settleMstSelect = settleMstSelect;
        this.settleMstUpdate = settleMstUpdate;
    }

    /**
     * 정산 집계 청크를 독립 트랜잭션({@code REQUIRES_NEW})으로 {@code TB_SETTLE_MST}에 Upsert한다.
     *
     * @param settleDate 정산일자 ({@code YYYYMMDD})
     * @param chunk      최대 500건의 고객별 일일 주문 집계 청크
     * @return 해당 청크의 순주문금액({@code netAmt}) 합계
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @LegacyRef(value = "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY", source = "docs/sample/pkg_settlement.pkb:45-77")
    @LegacyNote("[EX-TX] [EX-PERF] [EX-DBFUNC] 청크 단위 REQUIRES_NEW 커밋; String.format('%06d', seq)는 6자리 초과 시 절삭 미수행 (UC-DDL-08)")
    public BigDecimal upsertChunk(String settleDate, List<DailyOrderAggRes> chunk) {
        if (chunk == null || chunk.isEmpty()) {
            return BigDecimal.ZERO;
        }

        BigDecimal chunkNetTotal = BigDecimal.ZERO;
        for (DailyOrderAggRes row : chunk) {
            SettleMstSaveReq req = new SettleMstSaveReq(
                    settleDate,
                    row.getCustId(),
                    null,
                    row.getOrderCnt(),
                    row.getGrossAmt(),
                    row.getDiscountAmt(),
                    row.getTaxAmt(),
                    row.getNetAmt(),
                    SETTLE_STATUS_DONE
            );

            int updated = settleMstUpdate.updateSettleMst(req);
            if (updated == 0) {
                Long seq = settleMstSelect.selectOneNextSettleNo();
                if (seq == null) {
                    throw new OraOthersException("SEQ_SETTLE_NO.NEXTVAL returned null", null, LEGACY_REF, null);
                }
                req.setSettleNo(SETTLE_NO_PREFIX + settleDate + String.format("%06d", seq));
                settleMstUpdate.insertSettleMst(req);
            }

            if (row.getNetAmt() != null) {
                chunkNetTotal = chunkNetTotal.add(row.getNetAmt());
            }
        }

        return chunkNetTotal;
    }
}
