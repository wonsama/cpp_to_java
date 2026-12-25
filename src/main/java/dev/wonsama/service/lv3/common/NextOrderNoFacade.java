package dev.wonsama.service.lv3.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.service.lv2.common.FormatOrderNoFunction;
import org.springframework.stereotype.Service;

/**
 * 주문번호 채번 3Lv Facade ({@code Call Depth = 1}).
 *
 * <p>AS-IS {@code PKG_COMMON_UTIL.FUNC_NEXT_ORDER_NO}가 {@code FN_FORMAT_ORDER_NO}(2Lv)에 위임하던 구조를
 * 2Lv 간 호출 금지 규칙에 따라 3Lv Facade로 승격하였다.
 */
@Service
@LegacyRef(value = "PKG_COMMON_UTIL.FUNC_NEXT_ORDER_NO", source = "docs/sample/pkg_common_util.pkb:41-46")
@LegacyNote("[EX-DBFUNC] [DDL-INFERRED] FN_FORMAT_ORDER_NO(2Lv) 위임 래퍼. SEQ_ORDER_NO 속성 및 6자리 LPAD 초과 동작 확인 필요 (UC-DDL-08)")
public class NextOrderNoFacade {

    private final FormatOrderNoFunction formatOrderNoFunction;

    public NextOrderNoFacade(FormatOrderNoFunction formatOrderNoFunction) {
        this.formatOrderNoFunction = formatOrderNoFunction;
    }

    /**
     * 주문일자 기준 신규 주문번호를 채번한다.
     *
     * @param orderDate 주문일자 ({@code YYYYMMDD}, null 또는 8자리 미만 시 현재 일자 사용)
     * @return 채번된 주문번호 ({@code "ORD" + yyyyMMdd + 6자리 시퀀스})
     */
    @LegacyRef(value = "PKG_COMMON_UTIL.FUNC_NEXT_ORDER_NO", source = "docs/sample/pkg_common_util.pkb:41-46")
    @LegacyNote("[EX-DBFUNC] FormatOrderNoFunction(2Lv) 위임")
    public String nextOrderNo(String orderDate) {
        return formatOrderNoFunction.formatOrderNo(orderDate);
    }
}
