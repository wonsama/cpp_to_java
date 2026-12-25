package dev.wonsama.service.lv4.settlement;

import dev.wonsama.common.exception.OraApplicationException;
import dev.wonsama.service.lv2.common.WriteAuditLogProcedure;
import dev.wonsama.service.lv3.settlement.AggCustDailyFacade;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RunDailySettleBatchOrchestratorTest {

    @Mock
    private AggCustDailyFacade aggCustDailyFacade;

    @Mock
    private WriteAuditLogProcedure writeAuditLogProcedure;

    @Test
    void hasNoOuterTransactionalAnnotationOnClassOrMethod() throws Exception {
        assertThat(RunDailySettleBatchOrchestrator.class.getAnnotation(Transactional.class)).isNull();
        Method method = RunDailySettleBatchOrchestrator.class.getMethod("runDailySettleBatch", String.class);
        assertThat(method.getAnnotation(Transactional.class)).isNull();
    }

    @Test
    void runsBatchAndWritesStartAndCompleteInfoAuditLogs() {
        RunDailySettleBatchOrchestrator orchestrator =
                new RunDailySettleBatchOrchestrator(aggCustDailyFacade, writeAuditLogProcedure);
        when(aggCustDailyFacade.aggCustDaily("20261224"))
                .thenReturn(new AggCustDailyFacade.AggCustDailyResult(3, new BigDecimal("125000")));

        RunDailySettleBatchOrchestrator.RunDailySettleBatchResult result =
                orchestrator.runDailySettleBatch("20261224");

        assertThat(result.getErrCode()).isEqualTo(0);
        assertThat(result.getErrMsg()).isEqualTo("OK");
        assertThat(result.getProcCnt()).isEqualTo(3);
        assertThat(result.getTotNetAmt()).isEqualByComparingTo("125000");

        verify(writeAuditLogProcedure).writeAuditLog(
                eq("PKG_SETTLEMENT"),
                eq("PROC_RUN_DAILY_SETTLE_BATCH"),
                eq("INFO"),
                eq(0),
                eq("20261224"),
                eq("Batch start.")
        );
        verify(writeAuditLogProcedure).writeAuditLog(
                eq("PKG_SETTLEMENT"),
                eq("PROC_RUN_DAILY_SETTLE_BATCH"),
                eq("INFO"),
                eq(0),
                eq("20261224"),
                contains("custs=3")
        );
    }

    @Test
    void handlesOraMigrationExceptionAndWritesErrorAuditLog() {
        RunDailySettleBatchOrchestrator orchestrator =
                new RunDailySettleBatchOrchestrator(aggCustDailyFacade, writeAuditLogProcedure);
        when(aggCustDailyFacade.aggCustDaily("20261224"))
                .thenThrow(new OraApplicationException(-20301, "Settlement lock error", "PKG_SETTLEMENT.PROC_AGG_CUST_DAILY"));

        RunDailySettleBatchOrchestrator.RunDailySettleBatchResult result =
                orchestrator.runDailySettleBatch("20261224");

        assertThat(result.getErrCode()).isEqualTo(-20301);
        assertThat(result.getProcCnt()).isEqualTo(0);
        assertThat(result.getTotNetAmt()).isEqualByComparingTo("0");
        assertThat(result.getErrMsg()).contains("Settlement lock error");

        verify(writeAuditLogProcedure).writeAuditLog(
                eq("PKG_SETTLEMENT"),
                eq("PROC_RUN_DAILY_SETTLE_BATCH"),
                eq("ERROR"),
                eq(-20301),
                eq("20261224"),
                contains("Batch failed: Settlement lock error")
        );
    }

    @Test
    void handlesUnexpectedRuntimeExceptionWithDefaultCodeAndErrorAuditLog() {
        RunDailySettleBatchOrchestrator orchestrator =
                new RunDailySettleBatchOrchestrator(aggCustDailyFacade, writeAuditLogProcedure);
        when(aggCustDailyFacade.aggCustDaily("20261224"))
                .thenThrow(new IllegalStateException("Unexpected failure"));

        RunDailySettleBatchOrchestrator.RunDailySettleBatchResult result =
                orchestrator.runDailySettleBatch("20261224");

        assertThat(result.getErrCode()).isEqualTo(-20999);
        assertThat(result.getProcCnt()).isEqualTo(0);
        assertThat(result.getTotNetAmt()).isEqualByComparingTo("0");
        assertThat(result.getErrMsg()).isEqualTo("Unexpected failure");

        verify(writeAuditLogProcedure).writeAuditLog(
                eq("PKG_SETTLEMENT"),
                eq("PROC_RUN_DAILY_SETTLE_BATCH"),
                eq("ERROR"),
                eq(-20999),
                eq("20261224"),
                contains("Batch failed: Unexpected failure")
        );
    }
}
