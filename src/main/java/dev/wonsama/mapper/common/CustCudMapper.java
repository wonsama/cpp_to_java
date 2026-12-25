package dev.wonsama.mapper.common;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.common.CustBalanceUpdateReq;
import org.apache.ibatis.annotations.Mapper;

/**
 * {@code TB_CUST} Main Table 변경 전용 MyBatis CUD Mapper.
 */
@Mapper
@LegacyRef(value = "PKG_ORDER.PROC_PLACE_ORDER_MAIN", source = "docs/sample/pkg_order.pkb:372-375")
@LegacyNote("[DDL-INFERRED] TB_CUST 기준정보 공용 CUD Mapper (UC-DDL-02)")
public interface CustCudMapper {

    /**
     * 고객 여신 사용 잔액 증가 ({@code BALANCE_AMT + amount}).
     *
     * @param req 고객 ID 및 증가 금액
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_ORDER.PROC_PLACE_ORDER_MAIN", source = "docs/sample/pkg_order.pkb:372-375")
    int updateCustBalanceAdd(CustBalanceUpdateReq req);

    /**
     * 고객 여신 사용 잔액 차감 (0 하한).
     *
     * @param req 고객 ID 및 차감 금액
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_ORDER.PROC_CANCEL_ORDER", source = "docs/sample/pkg_order.pkb:235-241")
    int updateCustBalanceSubtractFloorZero(CustBalanceUpdateReq req);
}
