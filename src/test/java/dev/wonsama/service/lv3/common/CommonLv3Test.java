package dev.wonsama.service.lv3.common;

import dev.wonsama.service.lv2.common.CalcVatFunction;
import dev.wonsama.service.lv2.common.FormatOrderNoFunction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommonLv3Test {

    @Mock
    private FormatOrderNoFunction formatOrderNoFunction;

    @Mock
    private CalcVatFunction calcVatFunction;

    @Test
    void nextOrderNoDelegatesToFormatOrderNoFunction() {
        NextOrderNoFacade facade = new NextOrderNoFacade(formatOrderNoFunction);
        when(formatOrderNoFunction.formatOrderNo("20261225")).thenReturn("ORD20261225000007");

        String result = facade.nextOrderNo("20261225");

        assertThat(result).isEqualTo("ORD20261225000007");
        verify(formatOrderNoFunction).formatOrderNo("20261225");
    }

    @Test
    void calcTaxDelegatesToCalcVatFunction() {
        CalcTaxFacade facade = new CalcTaxFacade(calcVatFunction);
        BigDecimal supply = new BigDecimal("10000");
        when(calcVatFunction.calcVat(supply, "T")).thenReturn(new BigDecimal("1000"));
        when(calcVatFunction.calcVat(supply, "E")).thenReturn(BigDecimal.ZERO);

        assertThat(facade.calcTax(supply, "T")).isEqualByComparingTo("1000");
        assertThat(facade.calcTax(supply, "E")).isEqualByComparingTo("0");
        verify(calcVatFunction).calcVat(supply, "T");
        verify(calcVatFunction).calcVat(supply, "E");
    }
}
