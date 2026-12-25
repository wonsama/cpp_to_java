package dev.wonsama.service.lv1.common;

import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.common.CustRes;
import dev.wonsama.mapper.common.CustReadMapper;
import org.springframework.stereotype.Service;

/**
 * {@code TB_CUST} 조회 전담 1Lv Service.
 */
@Service
@LegacyRef(value = "PKG_COMMON_UTIL.FUNC_GET_DISCOUNT_RATE", source = "docs/sample/pkg_common_util.pkb:62-65")
public class CustSelect {

    private final CustReadMapper custReadMapper;

    public CustSelect(CustReadMapper custReadMapper) {
        this.custReadMapper = custReadMapper;
    }

    /**
     * 고객 ID 기준 단건 조회.
     *
     * @param custId 고객 ID
     * @return 고객 정보 (미존재 시 {@code null})
     */
    @LegacyRef(value = "PKG_ORDER.PROC_VALIDATE_ORDER_CREDIT", source = "docs/sample/pkg_order.pkb:36-39")
    public CustRes selectOneCustById(String custId) {
        return custReadMapper.selectOneCustById(custId);
    }
}
