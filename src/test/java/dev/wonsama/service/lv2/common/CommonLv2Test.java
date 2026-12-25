package dev.wonsama.service.lv2.common;

import dev.wonsama.common.exception.OraOthersException;
import dev.wonsama.dto.common.AuditLogInsertReq;
import dev.wonsama.dto.common.CustRes;
import dev.wonsama.service.lv1.common.AuditLogSelect;
import dev.wonsama.service.lv1.common.AuditLogUpdate;
import dev.wonsama.service.lv1.common.CustSelect;
import dev.wonsama.service.lv1.order.OrderMstSelect;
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
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommonLv2Test {

    @Mock
    private OrderMstSelect orderMstSelect;

    @Mock
    private CustSelect custSelect;

    @Mock
    private AuditLogSelect auditLogSelect;

    @Mock
    private AuditLogUpdate auditLogUpdate;

    @Test
    void calcVatHandlesNullNonPositiveExemptAndHalfUp() {
        CalcVatFunction fn = new CalcVatFunction();

        assertThat(fn.calcVat(null, "T")).isEqualByComparingTo("0");
        assertThat(fn.calcVat(BigDecimal.ZERO, "T")).isEqualByComparingTo("0");
        assertThat(fn.calcVat(new BigDecimal("-500"), "T")).isEqualByComparingTo("0");
        assertThat(fn.calcVat(new BigDecimal("10000"), "E")).isEqualByComparingTo("0");
        assertThat(fn.calcVat(new BigDecimal("10000"), " e ")).isEqualByComparingTo("0");
        assertThat(fn.calcVat(new BigDecimal("10000"), "T")).isEqualByComparingTo("1000");
        assertThat(fn.calcVat(new BigDecimal("10000"), null)).isEqualByComparingTo("1000");
        assertThat(fn.calcVat(new BigDecimal("10000"), "   ")).isEqualByComparingTo("1000");
        assertThat(fn.calcVat(new BigDecimal("1005"), "T")).isEqualByComparingTo("101");
        assertThat(fn.calcVat(new BigDecimal("1004"), "T")).isEqualByComparingTo("100");
    }

    @Test
    void custGradeNameMatchesDecodeRules() {
        CustGradeNameFunction fn = new CustGradeNameFunction();

        assertThat(fn.getCustGradeName("VIP")).isEqualTo("VIP Customer");
        assertThat(fn.getCustGradeName(" vip ")).isEqualTo("VIP Customer");
        assertThat(fn.getCustGradeName("GOLD")).isEqualTo("Gold Member");
        assertThat(fn.getCustGradeName("silver")).isEqualTo("Silver Member");
        assertThat(fn.getCustGradeName("BRONZE")).isEqualTo("Bronze Member");
        assertThat(fn.getCustGradeName(null)).isEqualTo("Bronze Member");
        assertThat(fn.getCustGradeName("   ")).isEqualTo("Bronze Member");
        assertThat(fn.getCustGradeName("PLATINUM")).isEqualTo("Unknown Grade");
    }

    @Test
    void formatOrderNoUsesDatePrefixOrTodayAndPadsSequence() {
        FormatOrderNoFunction fn = new FormatOrderNoFunction(orderMstSelect);
        when(orderMstSelect.selectOneNextOrderNo()).thenReturn(42L, 1L, 1234567L, null);

        assertThat(fn.formatOrderNo(" 20261225 ")).isEqualTo("ORD20261225000042");

        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        assertThat(fn.formatOrderNo(null)).isEqualTo("ORD" + today + "000001");
        assertThat(fn.formatOrderNo("202612")).isEqualTo("ORD" + today + "1234567");

        assertThatThrownBy(() -> fn.formatOrderNo("20261225"))
                .isInstanceOf(OraOthersException.class)
                .hasMessageContaining("SEQ_ORDER_NO.NEXTVAL");
    }

    @Test
    void getDiscountRateMapsGradesAndHandlesNoDataFound() {
        GetDiscountRateFunction fn = new GetDiscountRateFunction(custSelect);

        assertThat(fn.getDiscountRate("MISSING")).isEqualByComparingTo("0.0000");

        when(custSelect.selectOneCustById("C1")).thenReturn(custWithGrade("VIP"));
        when(custSelect.selectOneCustById("C2")).thenReturn(custWithGrade("GOLD"));
        when(custSelect.selectOneCustById("C3")).thenReturn(custWithGrade("SILVER"));
        when(custSelect.selectOneCustById("C4")).thenReturn(custWithGrade("BRONZE"));
        when(custSelect.selectOneCustById("C5")).thenReturn(custWithGrade(null));

        assertThat(fn.getDiscountRate("C1")).isEqualByComparingTo("0.1000");
        assertThat(fn.getDiscountRate("C2")).isEqualByComparingTo("0.0500");
        assertThat(fn.getDiscountRate("C3")).isEqualByComparingTo("0.0200");
        assertThat(fn.getDiscountRate("C4")).isEqualByComparingTo("0.0000");
        assertThat(fn.getDiscountRate("C5")).isEqualByComparingTo("0.0000");
    }

    @Test
    void unusedLegacyPingReturnsConstant() {
        assertThat(new UnusedLegacyPingFunction().unusedLegacyPing()).isEqualTo("LEGACY_PONG_9I");
    }

    @Test
    void writeAuditLogIsSeparateRequiresNewBean() throws NoSuchMethodException {
        assertThat(WriteAuditLogProcedure.class.getAnnotation(Service.class)).isNotNull();

        Method method = WriteAuditLogProcedure.class.getMethod(
                "writeAuditLog", String.class, String.class, String.class,
                Integer.class, String.class, String.class);
        Transactional tx = method.getAnnotation(Transactional.class);
        assertThat(tx).isNotNull();
        assertThat(tx.propagation()).isEqualTo(Propagation.REQUIRES_NEW);
    }

    @Test
    void writeAuditLogNormalizesDefaultsAndTruncatesFields() {
        WriteAuditLogProcedure proc = new WriteAuditLogProcedure(auditLogSelect, auditLogUpdate);
        when(auditLogSelect.selectOneNextAuditLogId()).thenReturn(99L, 100L);

        proc.writeAuditLog("", null, "debug", -20105, "", null);

        ArgumentCaptor<AuditLogInsertReq> captor = ArgumentCaptor.forClass(AuditLogInsertReq.class);
        verify(auditLogUpdate).insertAuditLog(captor.capture());
        AuditLogInsertReq first = captor.getValue();
        assertThat(first.getLogId()).isEqualTo(99L);
        assertThat(first.getPkgName()).isEqualTo("UNKNOWN");
        assertThat(first.getProcName()).isEqualTo("UNKNOWN");
        assertThat(first.getLogLevel()).isEqualTo("INFO");
        assertThat(first.getErrCode()).isEqualTo(-20105);
        assertThat(first.getRefKey()).isNull();
        assertThat(first.getLogMsg()).isEqualTo("(empty message)");

        String longPkg = "P".repeat(70);
        String longProc = "Q".repeat(100);
        String longRef = "R".repeat(80);
        String longMsg = "M".repeat(1200);
        proc.writeAuditLog(longPkg, longProc, "warn", null, longRef, longMsg);

        ArgumentCaptor<AuditLogInsertReq> captor2 = ArgumentCaptor.forClass(AuditLogInsertReq.class);
        verify(auditLogUpdate, org.mockito.Mockito.times(2)).insertAuditLog(captor2.capture());
        AuditLogInsertReq second = captor2.getAllValues().get(1);
        assertThat(second.getLogId()).isEqualTo(100L);
        assertThat(second.getPkgName()).hasSize(50);
        assertThat(second.getProcName()).hasSize(80);
        assertThat(second.getLogLevel()).isEqualTo("WARN");
        assertThat(second.getRefKey()).hasSize(50);
        assertThat(second.getLogMsg()).hasSize(1000);
    }

    @Test
    void writeAuditLogSwallowsRuntimeExceptions() {
        WriteAuditLogProcedure proc = new WriteAuditLogProcedure(auditLogSelect, auditLogUpdate);
        when(auditLogSelect.selectOneNextAuditLogId()).thenReturn(1L);
        when(auditLogUpdate.insertAuditLog(any(AuditLogInsertReq.class)))
                .thenThrow(new RuntimeException("db failure"));

        assertThatCode(() -> proc.writeAuditLog("PKG", "PROC", "ERROR", -1, "K1", "boom"))
                .doesNotThrowAnyException();
    }

    private CustRes custWithGrade(String grade) {
        CustRes cust = new CustRes();
        cust.setCustGrade(grade);
        return cust;
    }
}
