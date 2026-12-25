package dev.wonsama.service.lv1.common;

import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.common.CustBalanceUpdateReq;
import dev.wonsama.mapper.common.CustCudMapper;
import org.springframework.stereotype.Service;

/**
 * {@code TB_CUST} 변경 전담 1Lv Service.
 */
@Service
@LegacyRef(value = "PKG_ORDER.PROC_PLACE_ORDER_MAIN", source = "docs/sample/pkg_order.pkb:372-375")
public class CustUpdate {

    private final CustCudMapper custCudMapper;

    public CustUpdate(CustCudMapper custCudMapper) {
        this.custCudMapper = custCudMapper;
    }

    /**
     * 고객 여신 사용 잔액 증가.
     *
     * @param req 고객 ID 및 증가 금액
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_ORDER.PROC_PLACE_ORDER_MAIN", source = "docs/sample/pkg_order.pkb:372-375")
    public int updateCustBalanceAdd(CustBalanceUpdateReq req) {
        return custCudMapper.updateCustBalanceAdd(req);
    }

    /**
     * 고객 여신 사용 잔액 차감 (0 하한).
     *
     * @param req 고객 ID 및 차감 금액
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_ORDER.PROC_CANCEL_ORDER", source = "docs/sample/pkg_order.pkb:235-241")
    public int updateCustBalanceSubtractFloorZero(CustBalanceUpdateReq req) {
        return custCudMapper.updateCustBalanceSubtractFloorZero(req);
    }
}
