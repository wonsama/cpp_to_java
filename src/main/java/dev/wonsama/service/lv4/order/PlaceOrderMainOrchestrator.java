package dev.wonsama.service.lv4.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.common.exception.OraApplicationException;
import dev.wonsama.common.exception.OraDupValOnIndexException;
import dev.wonsama.common.exception.OraInvalidNumberException;
import dev.wonsama.common.exception.OraMigrationException;
import dev.wonsama.common.exception.OraValueErrorException;
import dev.wonsama.dto.common.CustBalanceUpdateReq;
import dev.wonsama.dto.order.OrderMstConfirmReq;
import dev.wonsama.dto.order.OrderMstInsertReq;
import dev.wonsama.service.lv1.common.CustUpdate;
import dev.wonsama.service.lv1.order.OrderMstUpdate;
import dev.wonsama.service.lv2.common.GetDiscountRateFunction;
import dev.wonsama.service.lv2.common.WriteAuditLogProcedure;
import dev.wonsama.service.lv2.order.ValidateOrderCreditProcedure;
import dev.wonsama.service.lv3.common.NextOrderNoFacade;
import dev.wonsama.service.lv3.order.CreateOrderItemFacade;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.NoTransactionException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 주문 생성 메인 진입점 4Lv Orchestrator.
 *
 * <p>AS-IS {@code PKG_ORDER.PROC_PLACE_ORDER_MAIN}의 {@code SAVEPOINT SP_PLACE_ORDER}/{@code ROLLBACK TO}
 * 구조를 Spring {@code @Transactional} 및 예외 시 rollback-only 마킹으로 대체하고,
 * {@code ERROR} 감사 로그는 별도 Spring Bean({@link WriteAuditLogProcedure}, {@code REQUIRES_NEW})으로 보존한다.
 * {@code IN OUT p_order_no}, {@code OUT p_net_amt}, {@code OUT p_err_code}, {@code OUT p_err_msg}는
 * {@link PlaceOrderMainResult}로 분리하였다.
 */
@Service
@LegacyRef(value = "PKG_ORDER.PROC_PLACE_ORDER_MAIN", source = "docs/sample/pkg_order.pkb:255-405")
@LegacyNote("[EX-TX] [DDL-INFERRED] [UC-EXT-05] [UC-ENV-01] SAVEPOINT/ROLLBACK TO -> @Transactional + "
        + "예외 시 rollbackOnly 마킹, ERROR 감사 로그는 별도 Bean WriteAuditLogProcedure(REQUIRES_NEW)로 분리. "
        + "p_err_code/p_err_msg 반환 계약, p_items_spec 최대 길이(2000)/구분자 규칙, "
        + "TB_ORDER_MST·TB_CUST DDL 확인 필요 (UC-DDL-02, UC-DDL-05)")
public class PlaceOrderMainOrchestrator {

    private static final String LEGACY_PKG_NAME = "PKG_ORDER";
    private static final String LEGACY_PROC_NAME = "PROC_PLACE_ORDER_MAIN";
    private static final String LEGACY_REF = LEGACY_PKG_NAME + "." + LEGACY_PROC_NAME;
    private static final String STATUS_CREATED = "CREATED";
    private static final int DEFAULT_ERR_CODE = -20999;
    private static final int MAX_ERR_MSG_LEN = 500;
    private static final DateTimeFormatter YYYYMMDD = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final GetDiscountRateFunction getDiscountRateFunction;
    private final ValidateOrderCreditProcedure validateOrderCreditProcedure;
    private final NextOrderNoFacade nextOrderNoFacade;
    private final OrderMstUpdate orderMstUpdate;
    private final CreateOrderItemFacade createOrderItemFacade;
    private final CustUpdate custUpdate;
    private final WriteAuditLogProcedure writeAuditLogProcedure;

    public PlaceOrderMainOrchestrator(GetDiscountRateFunction getDiscountRateFunction,
                                      ValidateOrderCreditProcedure validateOrderCreditProcedure,
                                      NextOrderNoFacade nextOrderNoFacade,
                                      OrderMstUpdate orderMstUpdate,
                                      CreateOrderItemFacade createOrderItemFacade,
                                      CustUpdate custUpdate,
                                      WriteAuditLogProcedure writeAuditLogProcedure) {
        this.getDiscountRateFunction = getDiscountRateFunction;
        this.validateOrderCreditProcedure = validateOrderCreditProcedure;
        this.nextOrderNoFacade = nextOrderNoFacade;
        this.orderMstUpdate = orderMstUpdate;
        this.createOrderItemFacade = createOrderItemFacade;
        this.custUpdate = custUpdate;
        this.writeAuditLogProcedure = writeAuditLogProcedure;
    }

    /**
     * 고객 검증, 주문번호 채번, 주문 헤더 등록, 품목 명세 파싱/상세 생성, 최종 여신 검증,
     * 주문 확정 및 여신 잔액 반영을 단일 트랜잭션으로 조율한다.
     *
     * <p>AS-IS {@code EXCEPTION} 블록과 동일하게, 오류 발생 시 현재 트랜잭션을 rollback-only로 표시하고
     * {@code REQUIRES_NEW} 감사 로그를 기록한 뒤 {@code errCode}/{@code errMsg}를 반환한다.
     *
     * @param custId    고객 ID
     * @param orderDate 주문일자 ({@code YYYYMMDD}, null 또는 8자리 외 값은 오늘 일자 사용)
     * @param itemsSpec 파이프({@code |}) 구분 품목 명세 (예: {@code "ITEM-A01:2|ITEM-B02:1"})
     * @param memo      주문 메모 (nullable, SQL에서 400자 절삭)
     * @param orderNo   사전 지정 주문번호 (nullable/공백 시 시퀀스 채번)
     * @return 처리 결과 ({@link PlaceOrderMainResult})
     */
    @Transactional
    @LegacyRef(value = "PKG_ORDER.PROC_PLACE_ORDER_MAIN", source = "docs/sample/pkg_order.pkb:255-405")
    @LegacyNote("[EX-TX] 예외 시 rollbackOnly 마킹 + WriteAuditLogProcedure(REQUIRES_NEW) ERROR 기록 후 errCode/errMsg 반환")
    public PlaceOrderMainResult placeOrderMain(String custId,
                                               String orderDate,
                                               String itemsSpec,
                                               String memo,
                                               String orderNo) {
        String resolvedOrderNo = orderNo;

        try {
            if (itemsSpec == null || itemsSpec.trim().isEmpty()) {
                throw new OraApplicationException(-20230, "Items spec is empty.", LEGACY_REF);
            }

            String resolvedOrderDate = resolveOrderDate(orderDate);

            BigDecimal discRate = getDiscountRateFunction.getDiscountRate(custId);
            validateOrderCreditProcedure.validateOrderCredit(custId, BigDecimal.ZERO);

            if (resolvedOrderNo == null || resolvedOrderNo.trim().isEmpty()) {
                resolvedOrderNo = nextOrderNoFacade.nextOrderNo(resolvedOrderDate);
            }

            orderMstUpdate.insertOrderMst(new OrderMstInsertReq(
                    resolvedOrderNo,
                    custId,
                    resolvedOrderDate,
                    STATUS_CREATED,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    memo
            ));

            String spec = itemsSpec.trim();
            int lineSeq = 0;
            BigDecimal totGross = BigDecimal.ZERO;
            BigDecimal totDisc = BigDecimal.ZERO;
            BigDecimal totTax = BigDecimal.ZERO;
            BigDecimal totNet = BigDecimal.ZERO;

            while (!spec.isEmpty()) {
                int pipePos = spec.indexOf('|');
                String token;
                if (pipePos >= 0) {
                    token = spec.substring(0, pipePos).trim();
                    spec = spec.substring(pipePos + 1).trim();
                } else {
                    token = spec;
                    spec = "";
                }

                if (!token.isEmpty()) {
                    int colonPos = token.indexOf(':');
                    if (colonPos <= 0) {
                        throw new OraApplicationException(-20231, "Invalid item token: " + token, LEGACY_REF);
                    }

                    String itemCd = token.substring(0, colonPos).trim();
                    String qtyStr = token.substring(colonPos + 1).trim();
                    long qty = parseQty(qtyStr);

                    lineSeq++;
                    CreateOrderItemFacade.CreateOrderItemResult lineResult =
                            createOrderItemFacade.createOrderItem(resolvedOrderNo, lineSeq, itemCd, qty, discRate);

                    totGross = totGross.add(safeAmount(lineResult.getLineGross()));
                    totDisc = totDisc.add(safeAmount(lineResult.getLineDisc()));
                    totTax = totTax.add(safeAmount(lineResult.getLineTax()));
                    totNet = totNet.add(safeAmount(lineResult.getLineNet()));
                }
            }

            if (lineSeq == 0) {
                throw new OraApplicationException(-20232, "No valid order lines parsed.", LEGACY_REF);
            }

            validateOrderCreditProcedure.validateOrderCredit(custId, totNet);

            orderMstUpdate.updateOrderMstConfirm(new OrderMstConfirmReq(
                    resolvedOrderNo,
                    totGross,
                    totDisc,
                    totTax,
                    totNet
            ));

            custUpdate.updateCustBalanceAdd(new CustBalanceUpdateReq(custId, totNet));

            writeAuditLogProcedure.writeAuditLog(
                    LEGACY_PKG_NAME,
                    LEGACY_PROC_NAME,
                    "INFO",
                    0,
                    resolvedOrderNo,
                    "Order confirmed. cust=" + custId + ", lines=" + lineSeq + ", net=" + totNet
            );

            return new PlaceOrderMainResult(resolvedOrderNo, totNet, 0, "OK");
        } catch (OraValueErrorException ex) {
            return handleError(resolvedOrderNo, -6502, "Numeric conversion error while parsing items_spec.");
        } catch (OraInvalidNumberException ex) {
            return handleError(resolvedOrderNo, -1722, "Invalid quantity format in items_spec.");
        } catch (DuplicateKeyException | OraDupValOnIndexException ex) {
            return handleError(resolvedOrderNo, -1, "Duplicate order number: " + resolvedOrderNo);
        } catch (OraMigrationException ex) {
            int errCode = ex.getSqlCode() != null ? ex.getSqlCode() : DEFAULT_ERR_CODE;
            return handleError(resolvedOrderNo, errCode, truncate(ex.getMessage(), MAX_ERR_MSG_LEN));
        } catch (RuntimeException ex) {
            return handleError(resolvedOrderNo, DEFAULT_ERR_CODE, truncate(ex.getMessage(), MAX_ERR_MSG_LEN));
        }
    }

    private PlaceOrderMainResult handleError(String orderNo, int errCode, String errMsg) {
        markRollbackOnlyIfActive();
        String safeMsg = truncate(errMsg, MAX_ERR_MSG_LEN);
        writeAuditLogProcedure.writeAuditLog(
                LEGACY_PKG_NAME,
                LEGACY_PROC_NAME,
                "ERROR",
                errCode,
                orderNo,
                safeMsg
        );
        return new PlaceOrderMainResult(orderNo, BigDecimal.ZERO, errCode, safeMsg);
    }

    private String resolveOrderDate(String orderDate) {
        if (orderDate == null || orderDate.trim().length() != 8) {
            return LocalDate.now().format(YYYYMMDD);
        }
        return orderDate.trim();
    }

    private long parseQty(String qtyStr) {
        try {
            return Long.parseLong(qtyStr);
        } catch (NumberFormatException ex) {
            throw new OraInvalidNumberException("Invalid quantity format in items_spec.", LEGACY_REF, ex);
        }
    }

    private BigDecimal safeAmount(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }

    private void markRollbackOnlyIfActive() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            try {
                TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            } catch (NoTransactionException ignore) {
                // 단위 테스트 등 트랜잭션 컨텍스트 미존재 시 무시
            }
        }
    }

    /**
     * {@code PROC_PLACE_ORDER_MAIN}의 {@code IN OUT p_order_no}, {@code OUT p_net_amt},
     * {@code OUT p_err_code}, {@code OUT p_err_msg} 분리 반환 객체.
     */
    public static final class PlaceOrderMainResult {

        private final String orderNo;
        private final BigDecimal netAmt;
        private final int errCode;
        private final String errMsg;

        public PlaceOrderMainResult(String orderNo, BigDecimal netAmt, int errCode, String errMsg) {
            this.orderNo = orderNo;
            this.netAmt = netAmt;
            this.errCode = errCode;
            this.errMsg = errMsg;
        }

        public String getOrderNo() {
            return orderNo;
        }

        public BigDecimal getNetAmt() {
            return netAmt;
        }

        public int getErrCode() {
            return errCode;
        }

        public String getErrMsg() {
            return errMsg;
        }
    }
}
