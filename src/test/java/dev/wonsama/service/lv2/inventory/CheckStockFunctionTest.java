package dev.wonsama.service.lv2.inventory;

import dev.wonsama.common.exception.OraApplicationException;
import dev.wonsama.dto.inventory.ItemRes;
import dev.wonsama.service.lv1.inventory.ItemSelect;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckStockFunctionTest {

    @Mock
    private ItemSelect itemSelect;

    @Test
    void rejectsNullZeroOrNegativeRequestQty() {
        CheckStockFunction fn = new CheckStockFunction(itemSelect);

        assertThatThrownBy(() -> fn.checkStock("I001", null))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20102);

        assertThatThrownBy(() -> fn.checkStock("I001", 0L))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20102);

        assertThatThrownBy(() -> fn.checkStock("I001", -3L))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20102);
    }

    @Test
    void throwsWhenItemNotFound() {
        CheckStockFunction fn = new CheckStockFunction(itemSelect);
        when(itemSelect.selectOneItemByCd("NONE")).thenReturn(null);

        assertThatThrownBy(() -> fn.checkStock("NONE", 5L))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20101);
    }

    @Test
    void checksSaleFlagAndStockQuantity() {
        CheckStockFunction fn = new CheckStockFunction(itemSelect);

        when(itemSelect.selectOneItemByCd("STOP")).thenReturn(item("N", 100L));
        CheckStockFunction.CheckStockResult stopped = fn.checkStock("STOP", 4L);
        assertThat(stopped.getAvailableYn()).isEqualTo("N");
        assertThat(stopped.getShortageQty()).isEqualTo(4L);

        when(itemSelect.selectOneItemByCd("OK")).thenReturn(item("Y", 10L));
        CheckStockFunction.CheckStockResult ok = fn.checkStock("OK", 10L);
        assertThat(ok.getAvailableYn()).isEqualTo("Y");
        assertThat(ok.getShortageQty()).isEqualTo(0L);

        when(itemSelect.selectOneItemByCd("LOW")).thenReturn(item("Y", 3L));
        CheckStockFunction.CheckStockResult low = fn.checkStock("LOW", 8L);
        assertThat(low.getAvailableYn()).isEqualTo("N");
        assertThat(low.getShortageQty()).isEqualTo(5L);

        when(itemSelect.selectOneItemByCd("NULLSTK")).thenReturn(item("Y", null));
        CheckStockFunction.CheckStockResult nullStock = fn.checkStock("NULLSTK", 2L);
        assertThat(nullStock.getAvailableYn()).isEqualTo("N");
        assertThat(nullStock.getShortageQty()).isEqualTo(2L);
    }

    private ItemRes item(String saleYn, Long stockQty) {
        ItemRes item = new ItemRes();
        item.setSaleYn(saleYn);
        item.setStockQty(stockQty);
        return item;
    }
}
