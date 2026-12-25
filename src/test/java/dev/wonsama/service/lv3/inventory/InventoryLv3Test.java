package dev.wonsama.service.lv3.inventory;

import dev.wonsama.common.exception.OraApplicationException;
import dev.wonsama.dto.inventory.InvHistInsertReq;
import dev.wonsama.dto.inventory.ItemRes;
import dev.wonsama.dto.inventory.ItemStockUpdateReq;
import dev.wonsama.dto.order.OrderDtlRes;
import dev.wonsama.dto.order.OrderDtlStatusUpdateReq;
import dev.wonsama.service.lv1.inventory.InvHistSelect;
import dev.wonsama.service.lv1.inventory.InvHistUpdate;
import dev.wonsama.service.lv1.inventory.ItemSelect;
import dev.wonsama.service.lv1.inventory.ItemUpdate;
import dev.wonsama.service.lv1.order.OrderDtlSelect;
import dev.wonsama.service.lv1.order.OrderDtlUpdate;
import dev.wonsama.service.lv2.common.WriteAuditLogProcedure;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryLv3Test {

    @Mock
    private ItemSelect itemSelect;

    @Mock
    private ItemUpdate itemUpdate;

    @Mock
    private InvHistSelect invHistSelect;

    @Mock
    private InvHistUpdate invHistUpdate;

    @Mock
    private WriteAuditLogProcedure writeAuditLogProcedure;

    @Mock
    private OrderDtlSelect orderDtlSelect;

    @Mock
    private OrderDtlUpdate orderDtlUpdate;

    @Test
    void adjustStockValidatesMoveQtyTypeAndItemExistence() {
        AdjustStockFacade facade = new AdjustStockFacade(
                itemSelect, itemUpdate, invHistSelect, invHistUpdate, writeAuditLogProcedure);

        assertThatThrownBy(() -> facade.adjustStock("I001", "O1", "OUT", 0L, null))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20103);

        assertThatThrownBy(() -> facade.adjustStock("I001", "O1", "OUT", -2L, null))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20103);

        assertThatThrownBy(() -> facade.adjustStock("I001", "O1", "INVALID", 1L, null))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20104);

        when(itemSelect.selectOneItemForUpdate("NONE")).thenReturn(null);
        assertThatThrownBy(() -> facade.adjustStock("NONE", "O1", null, 1L, null))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20101);

        verify(itemUpdate, never()).updateItemStockQty(any(ItemStockUpdateReq.class));
        verify(invHistUpdate, never()).insertInvHist(any(InvHistInsertReq.class));
    }

    @Test
    void adjustStockLogsWarnViaSeparateBeanAndThrowsWhenInsufficientStock() {
        AdjustStockFacade facade = new AdjustStockFacade(
                itemSelect, itemUpdate, invHistSelect, invHistUpdate, writeAuditLogProcedure);
        when(itemSelect.selectOneItemForUpdate("I001")).thenReturn(item(3L, 2L));

        assertThatThrownBy(() -> facade.adjustStock("I001", "O1", "OUT", 5L, "shortage"))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20105);

        verify(writeAuditLogProcedure).writeAuditLog(
                eq("PKG_INVENTORY"),
                eq("PROC_ADJUST_STOCK"),
                eq("WARN"),
                eq(-20105),
                eq("I001"),
                contains("Insufficient stock")
        );
        verify(itemUpdate, never()).updateItemStockQty(any(ItemStockUpdateReq.class));
        verify(invHistUpdate, never()).insertInvHist(any(InvHistInsertReq.class));
    }

    @Test
    void adjustStockLogsWarnWhenAfterQtyHitsSafeThreshold() {
        AdjustStockFacade facade = new AdjustStockFacade(
                itemSelect, itemUpdate, invHistSelect, invHistUpdate, writeAuditLogProcedure);
        when(itemSelect.selectOneItemForUpdate("I001")).thenReturn(item(10L, 5L));
        when(invHistSelect.selectOneNextInvHistId()).thenReturn(77L);

        long after = facade.adjustStock("I001", "O1", "RESERVE", 5L, "reserve stock");

        assertThat(after).isEqualTo(5L);
        verify(writeAuditLogProcedure).writeAuditLog(
                eq("PKG_INVENTORY"),
                eq("PROC_ADJUST_STOCK"),
                eq("WARN"),
                eq(0),
                eq("I001"),
                contains("safe threshold")
        );
    }

    @Test
    void adjustStockHandlesInOutReserveReleaseAndTruncatesRemark() {
        AdjustStockFacade facade = new AdjustStockFacade(
                itemSelect, itemUpdate, invHistSelect, invHistUpdate, writeAuditLogProcedure);
        when(itemSelect.selectOneItemForUpdate("I001"))
                .thenReturn(item(10L, 1L), item(10L, 1L), item(10L, 1L), item(10L, 1L));
        when(invHistSelect.selectOneNextInvHistId()).thenReturn(1L, 2L, 3L, 4L);

        String longRemark = "R".repeat(250);
        assertThat(facade.adjustStock("I001", "", "in", 5L, longRemark)).isEqualTo(15L);
        assertThat(facade.adjustStock("I001", "O1", "out", 4L, null)).isEqualTo(6L);
        assertThat(facade.adjustStock("I001", "O2", "RESERVE", 3L, "rsv")).isEqualTo(7L);
        assertThat(facade.adjustStock("I001", "O3", "RELEASE", 2L, "rel")).isEqualTo(12L);

        ArgumentCaptor<InvHistInsertReq> histCaptor = ArgumentCaptor.forClass(InvHistInsertReq.class);
        verify(invHistUpdate, org.mockito.Mockito.times(4)).insertInvHist(histCaptor.capture());

        InvHistInsertReq inReq = histCaptor.getAllValues().get(0);
        assertThat(inReq.getMoveType()).isEqualTo("IN");
        assertThat(inReq.getOrderNo()).isNull();
        assertThat(inReq.getBeforeQty()).isEqualTo(10L);
        assertThat(inReq.getAfterQty()).isEqualTo(15L);
        assertThat(inReq.getRemark()).hasSize(200);

        assertThat(histCaptor.getAllValues().get(1).getMoveType()).isEqualTo("OUT");
        assertThat(histCaptor.getAllValues().get(2).getMoveType()).isEqualTo("RESERVE");
        assertThat(histCaptor.getAllValues().get(3).getMoveType()).isEqualTo("RELEASE");
        verify(writeAuditLogProcedure, never()).writeAuditLog(any(), any(), any(), any(), any(), any());
    }

    @Test
    void releaseOrderStockReleasesActiveLinesAndReturnsCount() {
        AdjustStockFacade adjustStockFacade = org.mockito.Mockito.mock(AdjustStockFacade.class);
        ReleaseOrderStockFacade facade = new ReleaseOrderStockFacade(
                orderDtlSelect, orderDtlUpdate, adjustStockFacade);

        when(orderDtlSelect.selectListActiveOrderDtls("EMPTY")).thenReturn(Collections.emptyList());
        assertThat(facade.releaseOrderStock("EMPTY")).isEqualTo(0);

        OrderDtlRes line1 = activeLine("ORD1", 1, "I001", 3L);
        OrderDtlRes line2 = activeLine("ORD1", 2, "I002", 5L);
        when(orderDtlSelect.selectListActiveOrderDtls("ORD1")).thenReturn(Arrays.asList(line1, line2));

        int released = facade.releaseOrderStock("ORD1");

        assertThat(released).isEqualTo(2);
        verify(adjustStockFacade).adjustStock("I001", "ORD1", "RELEASE", 3L, "Order cancel line=1");
        verify(adjustStockFacade).adjustStock("I002", "ORD1", "RELEASE", 5L, "Order cancel line=2");

        ArgumentCaptor<OrderDtlStatusUpdateReq> statusCaptor = ArgumentCaptor.forClass(OrderDtlStatusUpdateReq.class);
        verify(orderDtlUpdate, org.mockito.Mockito.times(2)).updateOrderDtlStatus(statusCaptor.capture());
        assertThat(statusCaptor.getAllValues().get(0).getLineSeq()).isEqualTo(1);
        assertThat(statusCaptor.getAllValues().get(0).getLineStatus()).isEqualTo("CANCELLED");
        assertThat(statusCaptor.getAllValues().get(1).getLineSeq()).isEqualTo(2);
        assertThat(statusCaptor.getAllValues().get(1).getLineStatus()).isEqualTo("CANCELLED");
    }

    private ItemRes item(Long stockQty, Long safeStockQty) {
        ItemRes item = new ItemRes();
        item.setItemCd("I001");
        item.setStockQty(stockQty);
        item.setSafeStockQty(safeStockQty);
        return item;
    }

    private OrderDtlRes activeLine(String orderNo, int lineSeq, String itemCd, long qty) {
        OrderDtlRes dtl = new OrderDtlRes();
        dtl.setOrderNo(orderNo);
        dtl.setLineSeq(lineSeq);
        dtl.setItemCd(itemCd);
        dtl.setOrderQty(qty);
        dtl.setLineStatus("ACTIVE");
        return dtl;
    }
}
