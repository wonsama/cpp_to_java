package dev.wonsama.service.lv2.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * 부가세(VAT) 계산 Leaf 2Lv Service.
 *
 * <p>AS-IS {@code FN_CALC_VAT}의 순수 연산 로직을 Java {@link BigDecimal}로 전환하였다.
 */
@Service
@LegacyRef(value = "FN_CALC_VAT", source = "docs/sample/fn_calc_vat.sql:1-18")
@LegacyNote("[UC-ENV-01] Oracle ROUND(..., 0) 반올림 규칙은 RoundingMode.HALF_UP 기준으로 전환 (원본 동작 확인 필요)")
public class CalcVatFunction {

    private static final BigDecimal VAT_RATE = new BigDecimal("0.10");

    /**
     * 공급가액과 과세유형 기준 부가세를 계산한다.
     *
     * <p>공급가액이 {@code null}이거나 0 이하인 경우 {@code 0}을 반환하며,
     * 과세유형이 {@code 'E'}(면세)이면 {@code 0}, 그 외(기본 {@code 'T'})는 10% 반올림 정수를 반환한다.
     *
     * @param supplyAmt 공급가액
     * @param taxType   과세유형 ({@code 'E'}: 면세, {@code 'T'}: 과세)
     * @return 계산된 부가세 금액 (정수 스케일)
     */
    @LegacyRef(value = "FN_CALC_VAT", source = "docs/sample/fn_calc_vat.sql:1-18")
    @LegacyNote("[UC-ENV-01] Oracle ROUND(p_supply_amt * 0.10, 0) -> BigDecimal HALF_UP")
    public BigDecimal calcVat(BigDecimal supplyAmt, String taxType) {
        if (supplyAmt == null || supplyAmt.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }

        String trimmed = taxType == null ? "" : taxType.trim();
        String normalizedType = trimmed.isEmpty() ? "T" : trimmed.toUpperCase(Locale.ROOT);

        if ("E".equals(normalizedType)) {
            return BigDecimal.ZERO;
        }

        return supplyAmt.multiply(VAT_RATE).setScale(0, RoundingMode.HALF_UP);
    }
}
