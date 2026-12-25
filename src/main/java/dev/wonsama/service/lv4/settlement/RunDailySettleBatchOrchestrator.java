package dev.wonsama.service.lv4.settlement;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.common.exception.OraMigrationException;
import dev.wonsama.service.lv2.common.WriteAuditLogProcedure;
import dev.wonsama.service.lv3.settlement.AggCustDailyFacade;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 일일 정산 배치 실행 진입점 4Lv Orchestrator.
 *
 * <p>AS-IS {@code PKG_SETTLEMENT.PROC_RUN_DAILY_SETTLE_BATCH}의 배치 경계를 보존하기 위해
 * 외부 거대 {@code @Transactional}을 선언하지 않는다. 하위 {@link AggCustDailyFacade}(3Lv)가
 * 500건 청크마다 별도 Bean {@code SettleChunkTxFacade}({@code REQUIRES_NEW})로 독립 커밋한다.
 */
@Service
@LegacyRef(value = "PKG_SETTLEMENT.PROC_RUN_DAILY_SETTLE_BATCH", source = "docs/sample/pkg_settlement.pkb:118-160")
@LegacyNote("[UC-EXT-07] 외부 @Transactional 미선언: AggCustDailyFacade(3Lv)가 500건 청크별 REQUIRES_NEW로 독립 커밋. "
        + "외부 스케줄러/C++ 호출 위치 및 실패 시 재실행 멱등성 계약 확인 필요")
public class RunDailySettleBatchOrchestrator {

    private static final String LEGACY_PKG_NAME = "PKG_SETTLEMENT";
    private static final String LEGACY_PROC_NAME = "PROC_RUN_DAILY_SETTLE_BATCH";
    private static final int DEFAULT_ERR_CODE = -20999;
    private static final int MAX_ERR_MSG_LEN = 500;
    private static final DateTimeFormatter YYYYMMDD = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final AggCustDailyFacade aggCustDailyFacade;
    private final WriteAuditLogProcedure writeAuditLogProcedure;

    public RunDailySettleBatchOrchestrator(AggCustDailyFacade aggCustDailyFacade,
                                           WriteAuditLogProcedure writeAuditLogProcedure) {
        this.aggCustDailyFacade = aggCustDailyFacade;
        this.writeAuditLogProcedure = writeAuditLogProcedure;
    }

    /**
     * 정산일자 기준 일일 고객 정산 배치를 실행하고 시작/완료/오류 감사 로그를 기록한다.
     *
     * <p>청크별 독립 커밋 동등성 유지를 위해 본 메서드에는 {@code @Transactional}을 선언하지 않는다.
     * {@code OUT p_proc_cnt}, {@code OUT p_tot_net_amt}, {@code OUT p_err_code}, {@code OUT p_err_msg}는
     * {@link RunDailySettleBatchResult}로 분리하였다.
     *
     * @param settleDate 정산일자 ({@code YYYYMMDD}, null 또는 8자리 외 값은 오늘 일자 사용)
     * @return 배치 처리 결과 ({@link RunDailySettleBatchResult})
     */
    @LegacyRef(value = "PKG_SETTLEMENT.PROC_RUN_DAILY_SETTLE_BATCH", source = "docs/sample/pkg_settlement.pkb:118-160")
    @LegacyNote("외부 @Transactional 미선언: 청크별 독립 커밋(REQUIRES_NEW) 동등성 유지")
    public RunDailySettleBatchResult runDailySettleBatch(String settleDate) {
        String targetDate = resolveTargetDate(settleDate);

        try {
            writeAuditLogProcedure.writeAuditLog(
                    LEGACY_PKG_NAME,
                    LEGACY_PROC_NAME,
                    "INFO",
                    0,
                    targetDate,
                    "Batch start."
            );

            AggCustDailyFacade.AggCustDailyResult aggResult = aggCustDailyFacade.aggCustDaily(targetDate);
            int procCnt = aggResult != null ? aggResult.getProcCnt() : 0;
            BigDecimal totNetAmt = (aggResult != null && aggResult.getTotNetAmt() != null)
                    ? aggResult.getTotNetAmt()
                    : BigDecimal.ZERO;

            writeAuditLogProcedure.writeAuditLog(
                    LEGACY_PKG_NAME,
                    LEGACY_PROC_NAME,
                    "INFO",
                    0,
                    targetDate,
                    "Batch complete. custs=" + procCnt + ", net=" + totNetAmt
            );

            return new RunDailySettleBatchResult(procCnt, totNetAmt, 0, "OK");
        } catch (OraMigrationException ex) {
            int errCode = ex.getSqlCode() != null ? ex.getSqlCode() : DEFAULT_ERR_CODE;
            String errMsg = truncate(ex.getMessage(), MAX_ERR_MSG_LEN);
            writeAuditLogProcedure.writeAuditLog(
                    LEGACY_PKG_NAME,
                    LEGACY_PROC_NAME,
                    "ERROR",
                    errCode,
                    targetDate,
                    "Batch failed: " + errMsg
            );
            return new RunDailySettleBatchResult(0, BigDecimal.ZERO, errCode, errMsg);
        } catch (RuntimeException ex) {
            String errMsg = truncate(ex.getMessage(), MAX_ERR_MSG_LEN);
            writeAuditLogProcedure.writeAuditLog(
                    LEGACY_PKG_NAME,
                    LEGACY_PROC_NAME,
                    "ERROR",
                    DEFAULT_ERR_CODE,
                    targetDate,
                    "Batch failed: " + errMsg
            );
            return new RunDailySettleBatchResult(0, BigDecimal.ZERO, DEFAULT_ERR_CODE, errMsg);
        }
    }

    private String resolveTargetDate(String settleDate) {
        if (settleDate == null || settleDate.trim().length() != 8) {
            return LocalDate.now().format(YYYYMMDD);
        }
        return settleDate.trim();
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }

    /**
     * {@code PROC_RUN_DAILY_SETTLE_BATCH}의 {@code OUT p_proc_cnt}, {@code OUT p_tot_net_amt},
     * {@code OUT p_err_code}, {@code OUT p_err_msg} 분리 반환 객체.
     */
    public static final class RunDailySettleBatchResult {

        private final int procCnt;
        private final BigDecimal totNetAmt;
        private final int errCode;
        private final String errMsg;

        public RunDailySettleBatchResult(int procCnt, BigDecimal totNetAmt, int errCode, String errMsg) {
            this.procCnt = procCnt;
            this.totNetAmt = totNetAmt;
            this.errCode = errCode;
            this.errMsg = errMsg;
        }

        public int getProcCnt() {
            return procCnt;
        }

        public BigDecimal getTotNetAmt() {
            return totNetAmt;
        }

        public int getErrCode() {
            return errCode;
        }

        public String getErrMsg() {
            return errMsg;
        }
    }
}
