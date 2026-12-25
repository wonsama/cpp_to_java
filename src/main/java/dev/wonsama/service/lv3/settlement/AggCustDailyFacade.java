package dev.wonsama.service.lv3.settlement;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.order.DailyOrderAggRes;
import dev.wonsama.service.lv1.order.OrderMstSelect;
import dev.wonsama.service.lv2.common.WriteAuditLogProcedure;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * 고객별 일일 정산 집계 3Lv Facade ({@code Call Depth = 1}).
 *
 * <p>AS-IS {@code PKG_SETTLEMENT.PROC_AGG_CUST_DAILY}의 {@code BULK COLLECT LIMIT 500} + 루프 {@code COMMIT}
 * 구조를 재현하기 위해 외부 거대 {@code @Transactional}을 선언하지 않고,
 * 500건 단위 청크마다 별도 Spring Bean {@link SettleChunkTxFacade}({@code REQUIRES_NEW}, D=0)를 호출한다.
 */
@Service
@LegacyRef(value = "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY", source = "docs/sample/pkg_settlement.pkb:3-93")
@LegacyNote("[EX-PERF] [EX-TX] [EX-DBFUNC] BULK COLLECT LIMIT 500 + 루프 COMMIT -> 외부 @Transactional 미선언 + "
        + "별도 Bean SettleChunkTxFacade(REQUIRES_NEW, D=0) 청크 위임(self-invocation 금지). "
        + "SEQ_SETTLE_NO.NEXTVAL은 SettleMstSelect(1Lv) 비-CALLABLE 래핑. "
        + "대량 배치 성능 튜닝(ExecutorType.BATCH / MERGE) 후속 검토 대상")
public class AggCustDailyFacade {

    private static final String LEGACY_PKG_NAME = "PKG_SETTLEMENT";
    private static final String LEGACY_PROC_NAME = "PROC_AGG_CUST_DAILY";
    private static final int CHUNK_SIZE = 500;

    private final OrderMstSelect orderMstSelect;
    private final SettleChunkTxFacade settleChunkTxFacade;
    private final WriteAuditLogProcedure writeAuditLogProcedure;

    public AggCustDailyFacade(OrderMstSelect orderMstSelect,
                              SettleChunkTxFacade settleChunkTxFacade,
                              WriteAuditLogProcedure writeAuditLogProcedure) {
        this.orderMstSelect = orderMstSelect;
        this.settleChunkTxFacade = settleChunkTxFacade;
        this.writeAuditLogProcedure = writeAuditLogProcedure;
    }

    /**
     * 정산일자 기준 확정 주문 내역을 고객별로 집계하여 500건 청크 단위로 독립 커밋한다.
     *
     * <p>PL/SQL {@code OUT p_proc_cnt}, {@code OUT p_tot_net_amt}는 {@link AggCustDailyResult}로 분리하였다.
     * 각 청크가 독립 커밋({@code REQUIRES_NEW})되어야 하므로 본 메서드에는 {@code @Transactional}을 선언하지 않는다.
     *
     * @param settleDate 정산일자 ({@code YYYYMMDD})
     * @return 처리 고객 건수 및 총 순주문금액 ({@link AggCustDailyResult})
     */
    @LegacyRef(value = "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY", source = "docs/sample/pkg_settlement.pkb:3-93")
    @LegacyNote("[EX-PERF] [EX-TX] [EX-DBFUNC] 500건 청크별 REQUIRES_NEW 독립 커밋(외부 트랜잭션 미선언)")
    public AggCustDailyResult aggCustDaily(String settleDate) {
        List<DailyOrderAggRes> rows = orderMstSelect.selectListDailyOrderAgg(settleDate);

        int procCnt = 0;
        int batchCnt = 0;
        BigDecimal totNetAmt = BigDecimal.ZERO;

        if (rows != null && !rows.isEmpty()) {
            int totalSize = rows.size();
            for (int start = 0; start < totalSize; start += CHUNK_SIZE) {
                int end = Math.min(start + CHUNK_SIZE, totalSize);
                List<DailyOrderAggRes> chunk = rows.subList(start, end);

                BigDecimal chunkNet = settleChunkTxFacade.upsertChunk(settleDate, chunk);
                if (chunkNet != null) {
                    totNetAmt = totNetAmt.add(chunkNet);
                }
                procCnt += chunk.size();
                batchCnt++;
            }
        }

        writeAuditLogProcedure.writeAuditLog(
                LEGACY_PKG_NAME,
                LEGACY_PROC_NAME,
                "INFO",
                0,
                settleDate,
                "Aggregation done. chunks=" + batchCnt + ", custs=" + procCnt + ", net=" + totNetAmt
        );

        return new AggCustDailyResult(procCnt, totNetAmt);
    }

    /**
     * {@code PROC_AGG_CUST_DAILY}의 {@code OUT p_proc_cnt} 및 {@code OUT p_tot_net_amt} 분리 반환 객체.
     */
    public static final class AggCustDailyResult {

        private final int procCnt;
        private final BigDecimal totNetAmt;

        public AggCustDailyResult(int procCnt, BigDecimal totNetAmt) {
            this.procCnt = procCnt;
            this.totNetAmt = totNetAmt;
        }

        public int getProcCnt() {
            return procCnt;
        }

        public BigDecimal getTotNetAmt() {
            return totNetAmt;
        }
    }
}
