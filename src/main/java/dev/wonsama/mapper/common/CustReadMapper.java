package dev.wonsama.mapper.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.common.CustRes;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * {@code TB_CUST} Main Table 조회 전용 MyBatis Read Mapper.
 */
@Mapper
@LegacyRef(value = "PKG_COMMON_UTIL.FUNC_GET_DISCOUNT_RATE", source = "docs/sample/pkg_common_util.pkb:62-65")
@LegacyNote("[DDL-INFERRED] TB_CUST 기준정보 공용 Read Mapper (UC-DDL-02)")
public interface CustReadMapper {

    /**
     * 고객 ID 기준 단건 조회.
     *
     * @param custId 고객 ID
     * @return 고객 정보 (미존재 시 {@code null})
     */
    @LegacyRef(value = "PKG_ORDER.PROC_VALIDATE_ORDER_CREDIT", source = "docs/sample/pkg_order.pkb:36-39")
    CustRes selectOneCustById(@Param("custId") String custId);
}
