package dev.wonsama.service.lv2.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.common.exception.OraApplicationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 주문 라인 금액(총액/할인액) 계산 Leaf 2Lv Service.
 *
 * <p>AS-IS {@code PKG_ORDER.FUNC_CALC_LINE_AMT}의 반환값과 {@code OUT p_disc_amt} 파라미터를
 * {@link CalcLineAmtResult} 객체로 분리하여 반환한다.
 */
@Service
@LegacyRef(value = "PKG_ORDER.FUNC_CALC_LINE_AMT", source = "docs/sample/pkg_order.pkb:3-25")
@LegacyNote("[UC-ENV-01] Oracle ROUND(..., 0) 반올림 규칙은 RoundingMode.HALF_UP 기준으로 전환 (원본 동작 확인 필요)")
public class CalcLineAmtFunction {

    private static final String LEGACY_REF = "PKG_ORDER.FUNC_CALC_LINE_AMT";

    /**
     * 수량, 단가, 할인율 기준으로 주문 라인 총액 및 할인액을 계산한다.
     *
     * @param qty          주문 수량 (양수 필수)
     * @param unitPrice    단가 (0 이상, {@code null}은 0으로 처리)
     * @param discountRate 할인율 (0~1 범위, {@code null}은 0으로 처리)
     * @return 계산된 라인 총액({@code grossAmt}) 및 할인액({@code discAmt})
     * @throws OraApplicationException 수량/단가 오류({@code -20203}), 할인율 범위 오류({@code -20204})
     */
    @LegacyRef(value = "PKG_ORDER.FUNC_CALC_LINE_AMT", source = "docs/sample/pkg_order.pkb:3-25")
    @LegacyNote("[UC-ENV-01] ROUND(p_qty * p_unit_price, 0), ROUND(v_gross * v_rate, 0) -> BigDecimal HALF_UP")
    public CalcLineAmtResult calcLineAmt(Long qty, BigDecimal unitPrice, BigDecimal discountRate) {
        BigDecimal safeUnitPrice = unitPrice != null ? unitPrice : BigDecimal.ZERO;
        if (qty == null || qty <= 0L || safeUnitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new OraApplicationException(-20203, "Invalid qty or unit price.", LEGACY_REF);
        }

        BigDecimal safeRate = discountRate != null ? discountRate : BigDecimal.ZERO;
        if (safeRate.compareTo(BigDecimal.ZERO) < 0 || safeRate.compareTo(BigDecimal.ONE) > 0) {
            throw new OraApplicationException(-20204, "Discount rate must be between 0 and 1.", LEGACY_REF);
        }

        BigDecimal grossAmt = BigDecimal.valueOf(qty).multiply(safeUnitPrice).setScale(0, RoundingMode.HALF_UP);
        BigDecimal discAmt = grossAmt.multiply(safeRate).setScale(0, RoundingMode.HALF_UP);

        return new CalcLineAmtResult(grossAmt, discAmt);
    }

    /**
     * {@code FUNC_CALC_LINE_AMT} 반환값 및 {@code OUT p_disc_amt} 분리 결과 객체.
     */
    public static final class CalcLineAmtResult {

        private final BigDecimal grossAmt;
        private final BigDecimal discAmt;

        public CalcLineAmtResult(BigDecimal grossAmt, BigDecimal discAmt) {
            this.grossAmt = grossAmt;
            this.discAmt = discAmt;
        }

        public BigDecimal getGrossAmt() {
            return grossAmt;
        }

        public BigDecimal getDiscAmt() {
            return discAmt;
        }
    }
}
