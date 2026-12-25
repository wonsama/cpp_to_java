package dev.wonsama.service.lv2.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.common.CustRes;
import dev.wonsama.service.lv1.common.CustSelect;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * 고객 등급별 할인율 조회 Leaf 2Lv Service.
 *
 * <p>AS-IS {@code PKG_COMMON_UTIL.FUNC_GET_DISCOUNT_RATE} 로직을 1Lv {@link CustSelect} 호출 기반으로 전환하였다.
 */
@Service
@LegacyRef(value = "PKG_COMMON_UTIL.FUNC_GET_DISCOUNT_RATE", source = "docs/sample/pkg_common_util.pkb:56-81")
@LegacyNote("[DDL-INFERRED] TB_CUST.CUST_GRADE 도메인 값('VIP'|'GOLD'|'SILVER'|'BRONZE') 및 NULLABLE 확인 필요 (UC-DDL-02)")
public class GetDiscountRateFunction {

    private static final BigDecimal RATE_VIP = new BigDecimal("0.1000");
    private static final BigDecimal RATE_GOLD = new BigDecimal("0.0500");
    private static final BigDecimal RATE_SILVER = new BigDecimal("0.0200");
    private static final BigDecimal RATE_DEFAULT = new BigDecimal("0.0000");

    private final CustSelect custSelect;

    public GetDiscountRateFunction(CustSelect custSelect) {
        this.custSelect = custSelect;
    }

    /**
     * 고객 ID 기준으로 등급별 할인율을 반환한다.
     *
     * <p>고객 미존재({@code NO_DATA_FOUND}) 또는 그 외 등급인 경우 {@code 0.0000}을 반환한다.
     *
     * @param custId 고객 ID
     * @return 할인율 ({@code VIP=0.1000}, {@code GOLD=0.0500}, {@code SILVER=0.0200}, 기타/미존재={@code 0.0000})
     */
    @LegacyRef(value = "PKG_COMMON_UTIL.FUNC_GET_DISCOUNT_RATE", source = "docs/sample/pkg_common_util.pkb:56-81")
    public BigDecimal getDiscountRate(String custId) {
        CustRes cust = custSelect.selectOneCustById(custId);
        if (cust == null || cust.getCustGrade() == null) {
            return RATE_DEFAULT;
        }

        switch (cust.getCustGrade()) {
            case "VIP":
                return RATE_VIP;
            case "GOLD":
                return RATE_GOLD;
            case "SILVER":
                return RATE_SILVER;
            default:
                return RATE_DEFAULT;
        }
    }
}
