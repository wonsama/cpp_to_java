package dev.wonsama.service.lv4.order;

import dev.wonsama.dto.common.CustBalanceUpdateReq;
import dev.wonsama.dto.order.OrderMstConfirmReq;
import dev.wonsama.dto.order.OrderMstInsertReq;
import dev.wonsama.service.lv1.common.CustUpdate;
import dev.wonsama.service.lv1.order.OrderMstUpdate;
import dev.wonsama.service.lv2.common.GetDiscountRateFunction;
import dev.wonsama.service.lv2.common.WriteAuditLogProcedure;
import dev.wonsama.service.lv2.order.ValidateOrderCreditProcedure;
import dev.wonsama.service.lv3.common.NextOrderNoFacade;
import dev.wonsama.service.lv3.order.CreateOrderItemFacade;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlaceOrderMainOrchestratorTest {

    @Mock
    private GetDiscountRateFunction getDiscountRateFunction;

    @Mock
    private ValidateOrderCreditProcedure validateOrderCreditProcedure;

    @Mock
    private NextOrderNoFacade nextOrderNoFacade;

    @Mock
    private OrderMstUpdate orderMstUpdate;

    @Mock
    private CreateOrderItemFacade createOrderItemFacade;

    @Mock
    private CustUpdate custUpdate;

    @Mock
    private WriteAuditLogProcedure writeAuditLogProcedure;

    private PlaceOrderMainOrchestrator createOrchestrator() {
        return new PlaceOrderMainOrchestrator(
                getDiscountRateFunction,
                validateOrderCreditProcedure,
                nextOrderNoFacade,
                orderMstUpdate,
                createOrderItemFacade,
                custUpdate,
                writeAuditLogProcedure
        );
    }

    @Test
    void returnsMinus20230AndLogsErrorWhenItemsSpecIsEmpty() {
        PlaceOrderMainOrchestrator orchestrator = createOrchestrator();

        PlaceOrderMainOrchestrator.PlaceOrderMainResult result =
                orchestrator.placeOrderMain("CUST001", "20261225", "   ", "memo", "ORD001");

        assertThat(result.getErrCode()).isEqualTo(-20230);
        assertThat(result.getNetAmt()).isEqualByComparingTo("0");
        assertThat(result.getOrderNo()).isEqualTo("ORD001");
        verify(orderMstUpdate, never()).insertOrderMst(any(OrderMstInsertReq.class));
        verify(writeAuditLogProcedure).writeAuditLog(
                eq("PKG_ORDER"),
                eq("PROC_PLACE_ORDER_MAIN"),
                eq("ERROR"),
                eq(-20230),
                eq("ORD001"),
                contains("empty")
        );
    }

    @Test
    void returnsMinus20231AndLogsErrorWhenTokenMissingColon() {
        PlaceOrderMainOrchestrator orchestrator = createOrchestrator();
        when(getDiscountRateFunction.getDiscountRate("CUST001")).thenReturn(new BigDecimal("0.1000"));
        when(nextOrderNoFacade.nextOrderNo("20261225")).thenReturn("ORD20261225000001");

        PlaceOrderMainOrchestrator.PlaceOrderMainResult result =
                orchestrator.placeOrderMain("CUST001", "20261225", "ITEM-A01", "memo", null);

        assertThat(result.getErrCode()).isEqualTo(-20231);
        assertThat(result.getNetAmt()).isEqualByComparingTo("0");
        assertThat(result.getOrderNo()).isEqualTo("ORD20261225000001");
        verify(orderMstUpdate, never()).updateOrderMstConfirm(any(OrderMstConfirmReq.class));
        verify(writeAuditLogProcedure).writeAuditLog(
                eq("PKG_ORDER"),
                eq("PROC_PLACE_ORDER_MAIN"),
                eq("ERROR"),
                eq(-20231),
                eq("ORD20261225000001"),
                contains("Invalid item token")
        );
    }

    @Test
    void returnsMinus20232AndLogsErrorWhenOnlyPipesGiven() {
        PlaceOrderMainOrchestrator orchestrator = createOrchestrator();
        when(getDiscountRateFunction.getDiscountRate("CUST001")).thenReturn(BigDecimal.ZERO);
        when(nextOrderNoFacade.nextOrderNo("20261225")).thenReturn("ORD20261225000002");

        PlaceOrderMainOrchestrator.PlaceOrderMainResult result =
                orchestrator.placeOrderMain("CUST001", "20261225", " | | ", "memo", null);

        assertThat(result.getErrCode()).isEqualTo(-20232);
        assertThat(result.getNetAmt()).isEqualByComparingTo("0");
        verify(createOrderItemFacade, never()).createOrderItem(anyString(), anyInt(), anyString(), anyLong(), any());
        verify(writeAuditLogProcedure).writeAuditLog(
                eq("PKG_ORDER"),
                eq("PROC_PLACE_ORDER_MAIN"),
                eq("ERROR"),
                eq(-20232),
                eq("ORD20261225000002"),
                contains("No valid order lines")
        );
    }

    @Test
    void returnsMinus1722AndLogsErrorWhenQtyIsNonNumeric() {
        PlaceOrderMainOrchestrator orchestrator = createOrchestrator();
        when(getDiscountRateFunction.getDiscountRate("CUST001")).thenReturn(BigDecimal.ZERO);

        PlaceOrderMainOrchestrator.PlaceOrderMainResult result =
                orchestrator.placeOrderMain("CUST001", "20261225", "ITEM-A01:abc", "memo", "ORD-NUM");

        assertThat(result.getErrCode()).isEqualTo(-1722);
        assertThat(result.getNetAmt()).isEqualByComparingTo("0");
        assertThat(result.getErrMsg()).contains("Invalid quantity format");
        verify(writeAuditLogProcedure).writeAuditLog(
                eq("PKG_ORDER"),
                eq("PROC_PLACE_ORDER_MAIN"),
                eq("ERROR"),
                eq(-1722),
                eq("ORD-NUM"),
                anyString()
        );
    }

    @Test
    void returnsMinus1AndLogsErrorWhenDuplicateKeyThrown() {
        PlaceOrderMainOrchestrator orchestrator = createOrchestrator();
        when(getDiscountRateFunction.getDiscountRate("CUST001")).thenReturn(BigDecimal.ZERO);
        when(orderMstUpdate.insertOrderMst(any(OrderMstInsertReq.class)))
                .thenThrow(new DuplicateKeyException("ORA-00001"));

        PlaceOrderMainOrchestrator.PlaceOrderMainResult result =
                orchestrator.placeOrderMain("CUST001", "20261225", "ITEM-A01:1", "memo", "ORD-DUP");

        assertThat(result.getErrCode()).isEqualTo(-1);
        assertThat(result.getNetAmt()).isEqualByComparingTo("0");
        assertThat(result.getErrMsg()).contains("Duplicate order number: ORD-DUP");
        verify(writeAuditLogProcedure).writeAuditLog(
                eq("PKG_ORDER"),
                eq("PROC_PLACE_ORDER_MAIN"),
                eq("ERROR"),
                eq(-1),
                eq("ORD-DUP"),
                contains("Duplicate order number")
        );
    }

    @Test
    void placesOrderConfirmsTotalsUpdatesBalanceAndLogsInfoOnNormalFlow() {
        PlaceOrderMainOrchestrator orchestrator = createOrchestrator();
        when(getDiscountRateFunction.getDiscountRate("CUST001")).thenReturn(new BigDecimal("0.1000"));
        when(nextOrderNoFacade.nextOrderNo("20261225")).thenReturn("ORD20261225000010");
        when(createOrderItemFacade.createOrderItem("ORD20261225000010", 1, "ITEM-A01", 2L, new BigDecimal("0.1000")))
                .thenReturn(new CreateOrderItemFacade.CreateOrderItemResult(
                        new BigDecimal("20000"),
                        new BigDecimal("2000"),
                        new BigDecimal("1800"),
                        new BigDecimal("19800")
                ));
        when(createOrderItemFacade.createOrderItem("ORD20261225000010", 2, "ITEM-B02", 1L, new BigDecimal("0.1000")))
                .thenReturn(new CreateOrderItemFacade.CreateOrderItemResult(
                        new BigDecimal("10000"),
                        new BigDecimal("1000"),
                        new BigDecimal("900"),
                        new BigDecimal("9900")
                ));

        PlaceOrderMainOrchestrator.PlaceOrderMainResult result = orchestrator.placeOrderMain(
                "CUST001", "20261225", "ITEM-A01:2|ITEM-B02:1", "normal", null);

        assertThat(result.getErrCode()).isEqualTo(0);
        assertThat(result.getErrMsg()).isEqualTo("OK");
        assertThat(result.getOrderNo()).isEqualTo("ORD20261225000010");
        assertThat(result.getNetAmt()).isEqualByComparingTo("29700");

        verify(validateOrderCreditProcedure).validateOrderCredit("CUST001", BigDecimal.ZERO);
        verify(validateOrderCreditProcedure).validateOrderCredit("CUST001", new BigDecimal("29700"));

        ArgumentCaptor<OrderMstConfirmReq> confirmCaptor = ArgumentCaptor.forClass(OrderMstConfirmReq.class);
        verify(orderMstUpdate).updateOrderMstConfirm(confirmCaptor.capture());
        assertThat(confirmCaptor.getValue().getGrossAmt()).isEqualByComparingTo("30000");
        assertThat(confirmCaptor.getValue().getDiscountAmt()).isEqualByComparingTo("3000");
        assertThat(confirmCaptor.getValue().getTaxAmt()).isEqualByComparingTo("2700");
        assertThat(confirmCaptor.getValue().getNetAmt()).isEqualByComparingTo("29700");

        ArgumentCaptor<CustBalanceUpdateReq> balCaptor = ArgumentCaptor.forClass(CustBalanceUpdateReq.class);
        verify(custUpdate).updateCustBalanceAdd(balCaptor.capture());
        assertThat(balCaptor.getValue().getCustId()).isEqualTo("CUST001");
        assertThat(balCaptor.getValue().getAmount()).isEqualByComparingTo("29700");

        verify(writeAuditLogProcedure).writeAuditLog(
                eq("PKG_ORDER"),
                eq("PROC_PLACE_ORDER_MAIN"),
                eq("INFO"),
                eq(0),
                eq("ORD20261225000010"),
                contains("lines=2")
        );
    }
}
