package dev.wonsama.service.lv3.settlement;

import dev.wonsama.dto.order.DailyOrderAggRes;
import dev.wonsama.dto.settlement.SettleMstSaveReq;
import dev.wonsama.service.lv1.order.OrderMstSelect;
import dev.wonsama.service.lv1.settlement.SettleMstSelect;
import dev.wonsama.service.lv1.settlement.SettleMstUpdate;
import dev.wonsama.service.lv2.common.WriteAuditLogProcedure;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SettlementLv3Test {

    @Mock
    private SettleMstSelect settleMstSelect;

    @Mock
    private SettleMstUpdate settleMstUpdate;

    @Mock
    private OrderMstSelect orderMstSelect;

    @Mock
    private WriteAuditLogProcedure writeAuditLogProcedure;

    @Test
    void settleChunkTxFacadeIsSeparateRequiresNewBean() throws NoSuchMethodException {
        assertThat(SettleChunkTxFacade.class.getAnnotation(Service.class)).isNotNull();
        assertThat(SettleChunkTxFacade.class.getAnnotation(Transactional.class)).isNull();

        Method upsertChunk = SettleChunkTxFacade.class.getMethod("upsertChunk", String.class, List.class);
        Transactional tx = upsertChunk.getAnnotation(Transactional.class);
        assertThat(tx).isNotNull();
        assertThat(tx.propagation()).isEqualTo(Propagation.REQUIRES_NEW);
    }

    @Test
    void aggCustDailyHasNoOuterTransactionalAnnotation() throws NoSuchMethodException {
        assertThat(AggCustDailyFacade.class.getAnnotation(Service.class)).isNotNull();
        assertThat(AggCustDailyFacade.class.getAnnotation(Transactional.class)).isNull();

        Method aggCustDaily = AggCustDailyFacade.class.getMethod("aggCustDaily", String.class);
        assertThat(aggCustDaily.getAnnotation(Transactional.class)).isNull();
    }

    @Test
    void settleChunkTxFacadeInsertsWithSequenceOnlyWhenUpdateReturnsZero() {
        SettleChunkTxFacade facade = new SettleChunkTxFacade(settleMstSelect, settleMstUpdate);

        DailyOrderAggRes existingCust = aggRow("C1", "1000");
        DailyOrderAggRes newCust = aggRow("C2", "2500");

        when(settleMstUpdate.updateSettleMst(any(SettleMstSaveReq.class))).thenReturn(1, 0);
        when(settleMstSelect.selectOneNextSettleNo()).thenReturn(42L);

        BigDecimal total = facade.upsertChunk("20261225", Arrays.asList(existingCust, newCust));

        assertThat(total).isEqualByComparingTo("3500");
        verify(settleMstSelect, times(1)).selectOneNextSettleNo();

        ArgumentCaptor<SettleMstSaveReq> insertCaptor = ArgumentCaptor.forClass(SettleMstSaveReq.class);
        verify(settleMstUpdate, times(1)).insertSettleMst(insertCaptor.capture());
        SettleMstSaveReq inserted = insertCaptor.getValue();
        assertThat(inserted.getCustId()).isEqualTo("C2");
        assertThat(inserted.getSettleNo()).isEqualTo("STL20261225000042");
        assertThat(inserted.getSettleStatus()).isEqualTo("DONE");
    }

    @Test
    void settleChunkTxFacadeSkipsSequenceWhenAllUpdatesSucceed() {
        SettleChunkTxFacade facade = new SettleChunkTxFacade(settleMstSelect, settleMstUpdate);
        when(settleMstUpdate.updateSettleMst(any(SettleMstSaveReq.class))).thenReturn(1);

        BigDecimal total = facade.upsertChunk("20261225", Arrays.asList(aggRow("C1", "500"), aggRow("C2", "700")));

        assertThat(total).isEqualByComparingTo("1200");
        verify(settleMstSelect, never()).selectOneNextSettleNo();
        verify(settleMstUpdate, never()).insertSettleMst(any(SettleMstSaveReq.class));
    }

    @Test
    void aggCustDailyChunksRowsBy500AndLogsSummaryAudit() {
        SettleChunkTxFacade chunkTxFacade = mock(SettleChunkTxFacade.class);
        AggCustDailyFacade facade = new AggCustDailyFacade(
                orderMstSelect, chunkTxFacade, writeAuditLogProcedure);

        List<DailyOrderAggRes> rows = new ArrayList<>();
        for (int i = 0; i < 1205; i++) {
            rows.add(aggRow("C" + i, "10"));
        }
        when(orderMstSelect.selectListDailyOrderAgg("20261225")).thenReturn(rows);
        when(chunkTxFacade.upsertChunk(eq("20261225"), anyList()))
                .thenReturn(new BigDecimal("5000"), new BigDecimal("5000"), new BigDecimal("2050"));

        AggCustDailyFacade.AggCustDailyResult result = facade.aggCustDaily("20261225");

        assertThat(result.getProcCnt()).isEqualTo(1205);
        assertThat(result.getTotNetAmt()).isEqualByComparingTo("12050");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DailyOrderAggRes>> chunkCaptor = ArgumentCaptor.forClass(List.class);
        verify(chunkTxFacade, times(3)).upsertChunk(eq("20261225"), chunkCaptor.capture());
        assertThat(chunkCaptor.getAllValues().get(0)).hasSize(500);
        assertThat(chunkCaptor.getAllValues().get(1)).hasSize(500);
        assertThat(chunkCaptor.getAllValues().get(2)).hasSize(205);

        verify(writeAuditLogProcedure).writeAuditLog(
                eq("PKG_SETTLEMENT"),
                eq("PROC_AGG_CUST_DAILY"),
                eq("INFO"),
                eq(0),
                eq("20261225"),
                contains("chunks=3, custs=1205")
        );
    }

    private DailyOrderAggRes aggRow(String custId, String netAmt) {
        DailyOrderAggRes row = new DailyOrderAggRes();
        row.setCustId(custId);
        row.setOrderCnt(1L);
        row.setGrossAmt(new BigDecimal(netAmt));
        row.setDiscountAmt(BigDecimal.ZERO);
        row.setTaxAmt(BigDecimal.ZERO);
        row.setNetAmt(new BigDecimal(netAmt));
        return row;
    }
}
