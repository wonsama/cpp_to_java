package dev.wonsama.service.lv3.order;

import dev.wonsama.common.exception.OraApplicationException;
import dev.wonsama.common.exception.OraDupValOnIndexException;
import dev.wonsama.dto.inventory.ItemRes;
import dev.wonsama.dto.order.OrderDtlInsertReq;
import dev.wonsama.dto.order.OrderListItemRes;
import dev.wonsama.dto.order.OrderSearchCond;
import dev.wonsama.service.lv1.inventory.ItemSelect;
import dev.wonsama.service.lv1.order.OrderDtlUpdate;
import dev.wonsama.service.lv1.order.OrderMstSelect;
import dev.wonsama.service.lv2.inventory.CheckStockFunction;
import dev.wonsama.service.lv2.order.CalcLineAmtFunction;
import dev.wonsama.service.lv3.common.CalcTaxFacade;
import dev.wonsama.service.lv3.inventory.AdjustStockFacade;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderLv3Test {

    @Mock
    private OrderMstSelect orderMstSelect;

    @Mock
    private CheckStockFunction checkStockFunction;

    @Mock
    private ItemSelect itemSelect;

    @Mock
    private CalcLineAmtFunction calcLineAmtFunction;

    @Mock
    private CalcTaxFacade calcTaxFacade;

    @Mock
    private OrderDtlUpdate orderDtlUpdate;

    @Mock
    private AdjustStockFacade adjustStockFacade;

    @Test
    void getOrderListClampsPagingAndNormalizesBlankStringsToNull() {
        GetOrderListFacade facade = new GetOrderListFacade(orderMstSelect);
        OrderListItemRes row = new OrderListItemRes();
        row.setOrderNo("ORD20261225000001");
        when(orderMstSelect.selectCountOrdersByCond(any(OrderSearchCond.class))).thenReturn(1L);
        when(orderMstSelect.selectListOrdersByCond(any(OrderSearchCond.class)))
                .thenReturn(Collections.singletonList(row));

        GetOrderListFacade.GetOrderListResult res = facade.getOrderList(
                "", "", "20261201", "", new BigDecimal("1000"), 0, 999);

        assertThat(res.getTotalCnt()).isEqualTo(1L);
        assertThat(res.getItems()).hasSize(1);

        ArgumentCaptor<OrderSearchCond> captor = ArgumentCaptor.forClass(OrderSearchCond.class);
        verify(orderMstSelect).selectCountOrdersByCond(captor.capture());
        OrderSearchCond cond = captor.getValue();
        assertThat(cond.getCustId()).isNull();
        assertThat(cond.getOrderStatus()).isNull();
        assertThat(cond.getFromDate()).isEqualTo("20261201");
        assertThat(cond.getToDate()).isNull();
        assertThat(cond.getMinNetAmt()).isEqualByComparingTo("1000");
        assertThat(cond.getStartRowNum()).isEqualTo(1);
        assertThat(cond.getEndRowNum()).isEqualTo(20);
    }

    @Test
    void getOrderListComputesStartAndEndRowNumForValidPage() {
        GetOrderListFacade facade = new GetOrderListFacade(orderMstSelect);
        when(orderMstSelect.selectCountOrdersByCond(any(OrderSearchCond.class))).thenReturn(null);
        when(orderMstSelect.selectListOrdersByCond(any(OrderSearchCond.class))).thenReturn(null);

        GetOrderListFacade.GetOrderListResult res = facade.getOrderList(
                "C1", "CONFIRMED", "20261201", "20261231", null, 3, 50);

        assertThat(res.getTotalCnt()).isEqualTo(0L);
        assertThat(res.getItems()).isEmpty();

        ArgumentCaptor<OrderSearchCond> captor = ArgumentCaptor.forClass(OrderSearchCond.class);
        verify(orderMstSelect).selectListOrdersByCond(captor.capture());
        assertThat(captor.getValue().getStartRowNum()).isEqualTo(101);
        assertThat(captor.getValue().getEndRowNum()).isEqualTo(150);
    }

    @Test
    void createOrderItemThrowsWhenUnavailableOrInsufficient() {
        CreateOrderItemFacade facade = new CreateOrderItemFacade(
                checkStockFunction, itemSelect, calcLineAmtFunction,
                calcTaxFacade, orderDtlUpdate, adjustStockFacade);
        when(checkStockFunction.checkStock("I001", 5L))
                .thenReturn(new CheckStockFunction.CheckStockResult("N", 2L));

        assertThatThrownBy(() -> facade.createOrderItem("ORD1", 1, "I001", 5L, BigDecimal.ZERO))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20210);

        verify(orderDtlUpdate, never()).insertOrderDtl(any(OrderDtlInsertReq.class));
        verify(adjustStockFacade, never()).adjustStock(any(), any(), any(), any(), any());
    }

    @Test
    void createOrderItemMapsDuplicateExceptionsToMinus20211() {
        CreateOrderItemFacade facade = new CreateOrderItemFacade(
                checkStockFunction, itemSelect, calcLineAmtFunction,
                calcTaxFacade, orderDtlUpdate, adjustStockFacade);
        stubAvailableItem();

        when(orderDtlUpdate.insertOrderDtl(any(OrderDtlInsertReq.class)))
                .thenThrow(new DuplicateKeyException("dup pk"))
                .thenThrow(new OraDupValOnIndexException("dup ora", "PKG_ORDER.PROC_CREATE_ORDER_ITEM"));

        assertThatThrownBy(() -> facade.createOrderItem("ORD1", 1, "I001", 2L, new BigDecimal("0.10")))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20211);

        assertThatThrownBy(() -> facade.createOrderItem("ORD1", 1, "I001", 2L, new BigDecimal("0.10")))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20211);

        verify(adjustStockFacade, never()).adjustStock(any(), any(), any(), any(), any());
    }

    @Test
    void createOrderItemCalculatesAmountsInsertsLineAndAdjustsStock() {
        CreateOrderItemFacade facade = new CreateOrderItemFacade(
                checkStockFunction, itemSelect, calcLineAmtFunction,
                calcTaxFacade, orderDtlUpdate, adjustStockFacade);
        stubAvailableItem();

        CreateOrderItemFacade.CreateOrderItemResult res = facade.createOrderItem(
                "ORD1", 2, "I001", 2L, new BigDecimal("0.10"));

        assertThat(res.getLineGross()).isEqualByComparingTo("20000");
        assertThat(res.getLineDisc()).isEqualByComparingTo("2000");
        assertThat(res.getLineTax()).isEqualByComparingTo("1800");
        assertThat(res.getLineNet()).isEqualByComparingTo("19800");

        ArgumentCaptor<OrderDtlInsertReq> reqCaptor = ArgumentCaptor.forClass(OrderDtlInsertReq.class);
        verify(orderDtlUpdate).insertOrderDtl(reqCaptor.capture());
        OrderDtlInsertReq req = reqCaptor.getValue();
        assertThat(req.getOrderNo()).isEqualTo("ORD1");
        assertThat(req.getLineSeq()).isEqualTo(2);
        assertThat(req.getLineStatus()).isEqualTo("ACTIVE");
        assertThat(req.getLineNetAmt()).isEqualByComparingTo("19800");

        verify(adjustStockFacade).adjustStock("I001", "ORD1", "OUT", 2L, "Order create line=2");
    }

    private void stubAvailableItem() {
        when(checkStockFunction.checkStock("I001", 2L))
                .thenReturn(new CheckStockFunction.CheckStockResult("Y", 0L));
        ItemRes item = new ItemRes();
        item.setItemCd("I001");
        item.setUnitPrice(new BigDecimal("10000"));
        item.setTaxType("T");
        when(itemSelect.selectOneItemByCd("I001")).thenReturn(item);
        when(calcLineAmtFunction.calcLineAmt(2L, new BigDecimal("10000"), new BigDecimal("0.10")))
                .thenReturn(new CalcLineAmtFunction.CalcLineAmtResult(
                        new BigDecimal("20000"), new BigDecimal("2000")));
        when(calcTaxFacade.calcTax(new BigDecimal("18000"), "T"))
                .thenReturn(new BigDecimal("1800"));
    }
}
