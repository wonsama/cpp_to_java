package dev.wonsama.service.lv4.order;

import dev.wonsama.common.exception.OraApplicationException;
import dev.wonsama.dto.common.CustBalanceUpdateReq;
import dev.wonsama.dto.order.OrderMstCancelReq;
import dev.wonsama.dto.order.OrderMstRes;
import dev.wonsama.service.lv1.common.CustUpdate;
import dev.wonsama.service.lv1.order.OrderMstSelect;
import dev.wonsama.service.lv1.order.OrderMstUpdate;
import dev.wonsama.service.lv2.common.WriteAuditLogProcedure;
import dev.wonsama.service.lv3.inventory.ReleaseOrderStockFacade;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CancelOrderOrchestratorTest {

    @Mock
    private OrderMstSelect orderMstSelect;

    @Mock
    private ReleaseOrderStockFacade releaseOrderStockFacade;

    @Mock
    private OrderMstUpdate orderMstUpdate;

    @Mock
    private CustUpdate custUpdate;

    @Mock
    private WriteAuditLogProcedure writeAuditLogProcedure;

    @Test
    void cancelOrderThrowsMinus20221WhenOrderNotFound() {
        CancelOrderOrchestrator orchestrator = new CancelOrderOrchestrator(
                orderMstSelect, releaseOrderStockFacade, orderMstUpdate, custUpdate, writeAuditLogProcedure);
        when(orderMstSelect.selectOneOrderMstForUpdate("ORD_MISSING")).thenReturn(null);

        assertThatThrownBy(() -> orchestrator.cancelOrder("ORD_MISSING", "no order"))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20221);

        verify(releaseOrderStockFacade, never()).releaseOrderStock(any());
        verify(orderMstUpdate, never()).updateOrderMstCancel(any(OrderMstCancelReq.class));
        verify(custUpdate, never()).updateCustBalanceSubtractFloorZero(any(CustBalanceUpdateReq.class));
        verify(writeAuditLogProcedure, never()).writeAuditLog(any(), any(), any(), any(), any(), any());
    }

    @Test
    void cancelOrderThrowsMinus20220WhenAlreadyCancelled() {
        CancelOrderOrchestrator orchestrator = new CancelOrderOrchestrator(
                orderMstSelect, releaseOrderStockFacade, orderMstUpdate, custUpdate, writeAuditLogProcedure);
        OrderMstRes existing = new OrderMstRes();
        existing.setOrderNo("ORD001");
        existing.setOrderStatus("CANCELLED");
        when(orderMstSelect.selectOneOrderMstForUpdate("ORD001")).thenReturn(existing);

        assertThatThrownBy(() -> orchestrator.cancelOrder("ORD001", "dup cancel"))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20220);

        verify(releaseOrderStockFacade, never()).releaseOrderStock(any());
        verify(orderMstUpdate, never()).updateOrderMstCancel(any(OrderMstCancelReq.class));
        verify(custUpdate, never()).updateCustBalanceSubtractFloorZero(any(CustBalanceUpdateReq.class));
        verify(writeAuditLogProcedure, never()).writeAuditLog(any(), any(), any(), any(), any(), any());
    }

    @Test
    void cancelOrderReleasesStockUpdatesMasterRefundsBalanceAndLogsInfo() {
        CancelOrderOrchestrator orchestrator = new CancelOrderOrchestrator(
                orderMstSelect, releaseOrderStockFacade, orderMstUpdate, custUpdate, writeAuditLogProcedure);
        OrderMstRes existing = new OrderMstRes();
        existing.setOrderNo("ORD002");
        existing.setCustId("CUST001");
        existing.setOrderStatus("CONFIRMED");
        existing.setNetAmt(new BigDecimal("19800"));
        when(orderMstSelect.selectOneOrderMstForUpdate("ORD002")).thenReturn(existing);
        when(releaseOrderStockFacade.releaseOrderStock("ORD002")).thenReturn(2);

        CancelOrderOrchestrator.CancelOrderResult result = orchestrator.cancelOrder("ORD002", "Customer request");

        assertThat(result.getReleasedCnt()).isEqualTo(2);
        assertThat(result.getRefundAmt()).isEqualByComparingTo("19800");

        ArgumentCaptor<OrderMstCancelReq> cancelCaptor = ArgumentCaptor.forClass(OrderMstCancelReq.class);
        verify(orderMstUpdate).updateOrderMstCancel(cancelCaptor.capture());
        assertThat(cancelCaptor.getValue().getOrderNo()).isEqualTo("ORD002");
        assertThat(cancelCaptor.getValue().getReason()).isEqualTo("Customer request");

        ArgumentCaptor<CustBalanceUpdateReq> balCaptor = ArgumentCaptor.forClass(CustBalanceUpdateReq.class);
        verify(custUpdate).updateCustBalanceSubtractFloorZero(balCaptor.capture());
        assertThat(balCaptor.getValue().getCustId()).isEqualTo("CUST001");
        assertThat(balCaptor.getValue().getAmount()).isEqualByComparingTo("19800");

        verify(writeAuditLogProcedure).writeAuditLog(
                eq("PKG_ORDER"),
                eq("PROC_CANCEL_ORDER"),
                eq("INFO"),
                eq(0),
                eq("ORD002"),
                contains("releasedLines=2")
        );
    }

    @Test
    void cancelOrderTreatsNullNetAmtAsZeroRefund() {
        CancelOrderOrchestrator orchestrator = new CancelOrderOrchestrator(
                orderMstSelect, releaseOrderStockFacade, orderMstUpdate, custUpdate, writeAuditLogProcedure);
        OrderMstRes existing = new OrderMstRes();
        existing.setOrderNo("ORD003");
        existing.setCustId("CUST002");
        existing.setOrderStatus("CREATED");
        existing.setNetAmt(null);
        when(orderMstSelect.selectOneOrderMstForUpdate("ORD003")).thenReturn(existing);
        when(releaseOrderStockFacade.releaseOrderStock("ORD003")).thenReturn(0);

        CancelOrderOrchestrator.CancelOrderResult result = orchestrator.cancelOrder("ORD003", null);

        assertThat(result.getReleasedCnt()).isEqualTo(0);
        assertThat(result.getRefundAmt()).isEqualByComparingTo("0");

        ArgumentCaptor<CustBalanceUpdateReq> balCaptor = ArgumentCaptor.forClass(CustBalanceUpdateReq.class);
        verify(custUpdate).updateCustBalanceSubtractFloorZero(balCaptor.capture());
        assertThat(balCaptor.getValue().getAmount()).isEqualByComparingTo("0");
    }
}
