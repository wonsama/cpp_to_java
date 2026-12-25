package dev.wonsama.service.lv3.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.service.lv2.common.CalcVatFunction;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * 세액(VAT) 계산 3Lv Facade ({@code Call Depth = 1}).
 *
 * <p>AS-IS {@code PKG_COMMON_UTIL.FUNC_CALC_TAX}가 {@code FN_CALC_VAT}(2Lv)에 위임하던 구조를
 * 2Lv 간 호출 금지 규칙에 따라 3Lv Facade로 승격하였다.
 */
@Service
@LegacyRef(value = "PKG_COMMON_UTIL.FUNC_CALC_TAX", source = "docs/sample/pkg_common_util.pkb:48-54")
@LegacyNote("[UC-ENV-01] FN_CALC_VAT(2Lv) 위임 래퍼 (Oracle ROUND -> BigDecimal HALF_UP 기준)")
public class CalcTaxFacade {

    private final CalcVatFunction calcVatFunction;

    public CalcTaxFacade(CalcVatFunction calcVatFunction) {
        this.calcVatFunction = calcVatFunction;
    }

    /**
     * 공급가액과 과세유형 기준 세액(VAT)을 계산한다.
     *
     * @param supplyAmt 공급가액
     * @param taxType   과세유형 ({@code 'E'}: 면세, {@code 'T'}: 과세)
     * @return 계산된 세액 (정수 스케일)
     */
    @LegacyRef(value = "PKG_COMMON_UTIL.FUNC_CALC_TAX", source = "docs/sample/pkg_common_util.pkb:48-54")
    public BigDecimal calcTax(BigDecimal supplyAmt, String taxType) {
        return calcVatFunction.calcVat(supplyAmt, taxType);
    }
}
