package dev.wonsama.service.lv2.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.common.exception.OraApplicationException;
import dev.wonsama.common.exception.OraTooManyRowsException;
import dev.wonsama.dto.common.CustRes;
import dev.wonsama.service.lv1.common.CustSelect;
import org.apache.ibatis.exceptions.TooManyResultsException;
import org.mybatis.spring.MyBatisSystemException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * 주문 여신 한도 검증 Leaf 2Lv Service.
 *
 * <p>AS-IS {@code PKG_ORDER.PROC_VALIDATE_ORDER_CREDIT}의 {@code IN OUT p_remain_credit} 파라미터를
 * 반환값({@link BigDecimal})으로 분리하여 구현한다.
 */
@Service
@LegacyRef(value = "PKG_ORDER.PROC_VALIDATE_ORDER_CREDIT", source = "docs/sample/pkg_order.pkb:27-58")
@LegacyNote("[DDL-INFERRED] TB_CUST PK 제약·CREDIT_LIMIT/BALANCE_AMT 정밀도·NULLABLE 확인 필요 (UC-DDL-02)")
public class ValidateOrderCreditProcedure {

    private static final String LEGACY_REF = "PKG_ORDER.PROC_VALIDATE_ORDER_CREDIT";

    private final CustSelect custSelect;

    public ValidateOrderCreditProcedure(CustSelect custSelect) {
        this.custSelect = custSelect;
    }

    /**
     * 고객 상태 및 잔여 여신 한도를 검증하고 잔여 여신 금액을 반환한다.
     *
     * @param custId 고객 ID
     * @param addAmt 추가 주문 금액 ({@code null}은 0으로 처리)
     * @return 잔여 여신 금액 ({@code CREDIT_LIMIT - BALANCE_AMT})
     * @throws OraApplicationException 고객 미존재({@code -20200}), 비활성 고객({@code -20201}),
     *                                 여신 초과({@code -20202}), 중복 고객 행({@code -20299})
     */
    @LegacyRef(value = "PKG_ORDER.PROC_VALIDATE_ORDER_CREDIT", source = "docs/sample/pkg_order.pkb:27-58")
    public BigDecimal validateOrderCredit(String custId, BigDecimal addAmt) {
        CustRes cust;
        try {
            cust = custSelect.selectOneCustById(custId);
        } catch (TooManyResultsException | OraTooManyRowsException ex) {
            throw new OraApplicationException(
                    -20299, "Duplicate customer rows detected: " + custId, LEGACY_REF, ex);
        } catch (MyBatisSystemException ex) {
            if (isTooManyRowsCause(ex)) {
                throw new OraApplicationException(
                        -20299, "Duplicate customer rows detected: " + custId, LEGACY_REF, ex);
            }
            throw ex;
        }

        if (cust == null) {
            throw new OraApplicationException(-20200, "Customer not found: " + custId, LEGACY_REF);
        }

        if (!"ACTIVE".equals(cust.getCustStatus())) {
            throw new OraApplicationException(
                    -20201,
                    "Customer is not active: " + custId + " (" + cust.getCustStatus() + ")",
                    LEGACY_REF
            );
        }

        BigDecimal creditLimit = cust.getCreditLimit() != null ? cust.getCreditLimit() : BigDecimal.ZERO;
        BigDecimal balanceAmt = cust.getBalanceAmt() != null ? cust.getBalanceAmt() : BigDecimal.ZERO;
        BigDecimal remainCredit = creditLimit.subtract(balanceAmt);

        BigDecimal safeAddAmt = addAmt != null ? addAmt : BigDecimal.ZERO;
        if (safeAddAmt.compareTo(remainCredit) > 0) {
            throw new OraApplicationException(
                    -20202,
                    "Credit limit exceeded. remain=" + remainCredit + ", req=" + addAmt,
                    LEGACY_REF
            );
        }

        return remainCredit;
    }

    private boolean isTooManyRowsCause(Throwable error) {
        Throwable current = error.getCause();
        while (current != null) {
            if (current instanceof TooManyResultsException || current instanceof OraTooManyRowsException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
