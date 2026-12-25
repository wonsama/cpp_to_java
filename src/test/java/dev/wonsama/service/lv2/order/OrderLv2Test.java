package dev.wonsama.service.lv2.order;

import dev.wonsama.common.exception.OraApplicationException;
import dev.wonsama.common.exception.OraTooManyRowsException;
import dev.wonsama.dto.common.CustRes;
import dev.wonsama.service.lv1.common.CustSelect;
import org.apache.ibatis.exceptions.TooManyResultsException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mybatis.spring.MyBatisSystemException;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderLv2Test {

    @Mock
    private CustSelect custSelect;

    @Test
    void calcLineAmtComputesGrossAndDiscWithHalfUpAndValidatesInputs() {
        CalcLineAmtFunction fn = new CalcLineAmtFunction();

        CalcLineAmtFunction.CalcLineAmtResult res =
                fn.calcLineAmt(3L, new BigDecimal("1005.5"), new BigDecimal("0.05"));
        // 3 * 1005.5 = 3016.5 -> HALF_UP 3017; 3017 * 0.05 = 150.85 -> 151
        assertThat(res.getGrossAmt()).isEqualByComparingTo("3017");
        assertThat(res.getDiscAmt()).isEqualByComparingTo("151");

        CalcLineAmtFunction.CalcLineAmtResult defaults = fn.calcLineAmt(2L, null, null);
        assertThat(defaults.getGrossAmt()).isEqualByComparingTo("0");
        assertThat(defaults.getDiscAmt()).isEqualByComparingTo("0");

        assertThatThrownBy(() -> fn.calcLineAmt(0L, new BigDecimal("100"), BigDecimal.ZERO))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20203);

        assertThatThrownBy(() -> fn.calcLineAmt(1L, new BigDecimal("-1"), BigDecimal.ZERO))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20203);

        assertThatThrownBy(() -> fn.calcLineAmt(1L, new BigDecimal("100"), new BigDecimal("-0.01")))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20204);

        assertThatThrownBy(() -> fn.calcLineAmt(1L, new BigDecimal("100"), new BigDecimal("1.01")))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20204);
    }

    @Test
    void validateOrderCreditReturnsRemainingCreditAndHandlesNulls() {
        ValidateOrderCreditProcedure proc = new ValidateOrderCreditProcedure(custSelect);
        when(custSelect.selectOneCustById("C1"))
                .thenReturn(cust("ACTIVE", new BigDecimal("1000"), new BigDecimal("300")));
        when(custSelect.selectOneCustById("C2"))
                .thenReturn(cust("ACTIVE", null, null));

        assertThat(proc.validateOrderCredit("C1", new BigDecimal("700"))).isEqualByComparingTo("700");
        assertThat(proc.validateOrderCredit("C1", null)).isEqualByComparingTo("700");
        assertThat(proc.validateOrderCredit("C2", null)).isEqualByComparingTo("0");
    }

    @Test
    void validateOrderCreditMapsBusinessErrors() {
        ValidateOrderCreditProcedure proc = new ValidateOrderCreditProcedure(custSelect);
        when(custSelect.selectOneCustById("NONE")).thenReturn(null);
        when(custSelect.selectOneCustById("INACT"))
                .thenReturn(cust("SUSPENDED", new BigDecimal("1000"), BigDecimal.ZERO));
        when(custSelect.selectOneCustById("OVER"))
                .thenReturn(cust("ACTIVE", new BigDecimal("500"), new BigDecimal("400")));

        assertThatThrownBy(() -> proc.validateOrderCredit("NONE", BigDecimal.TEN))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20200);

        assertThatThrownBy(() -> proc.validateOrderCredit("INACT", BigDecimal.TEN))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20201);

        assertThatThrownBy(() -> proc.validateOrderCredit("OVER", new BigDecimal("101")))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20202);
    }

    @Test
    void validateOrderCreditMapsTooManyRowsToMinus20299() {
        ValidateOrderCreditProcedure proc = new ValidateOrderCreditProcedure(custSelect);
        when(custSelect.selectOneCustById("DUP1")).thenThrow(new TooManyResultsException("dup"));
        when(custSelect.selectOneCustById("DUP2")).thenThrow(new OraTooManyRowsException("dup"));
        when(custSelect.selectOneCustById("DUP3"))
                .thenThrow(new MyBatisSystemException(new TooManyResultsException("wrapped")));
        MyBatisSystemException other = new MyBatisSystemException(new IllegalStateException("other"));
        when(custSelect.selectOneCustById("SYSERR")).thenThrow(other);

        assertThatThrownBy(() -> proc.validateOrderCredit("DUP1", BigDecimal.ONE))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20299);

        assertThatThrownBy(() -> proc.validateOrderCredit("DUP2", BigDecimal.ONE))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20299);

        assertThatThrownBy(() -> proc.validateOrderCredit("DUP3", BigDecimal.ONE))
                .isInstanceOf(OraApplicationException.class)
                .extracting("errorCode")
                .isEqualTo(-20299);

        assertThatThrownBy(() -> proc.validateOrderCredit("SYSERR", BigDecimal.ONE))
                .isSameAs(other);
    }

    private CustRes cust(String status, BigDecimal limit, BigDecimal balance) {
        CustRes cust = new CustRes();
        cust.setCustStatus(status);
        cust.setCreditLimit(limit);
        cust.setBalanceAmt(balance);
        return cust;
    }
}
