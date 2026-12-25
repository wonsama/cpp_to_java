package dev.wonsama.service.lv3.order;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.common.exception.OraApplicationException;
import dev.wonsama.common.exception.OraDupValOnIndexException;
import dev.wonsama.dto.inventory.ItemRes;
import dev.wonsama.dto.order.OrderDtlInsertReq;
import dev.wonsama.service.lv1.inventory.ItemSelect;
import dev.wonsama.service.lv1.order.OrderDtlUpdate;
import dev.wonsama.service.lv2.inventory.CheckStockFunction;
import dev.wonsama.service.lv2.order.CalcLineAmtFunction;
import dev.wonsama.service.lv3.common.CalcTaxFacade;
import dev.wonsama.service.lv3.inventory.AdjustStockFacade;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 주문 상세 라인 생성 및 재고 차감 3Lv Facade ({@code Call Depth = 2}).
 *
 * <p>AS-IS {@code PKG_ORDER.PROC_CREATE_ORDER_ITEM}의 {@code OUT}/{@code IN OUT} 4개 금액 파라미터를
 * {@link CreateOrderItemResult}로 분리하였다. 단방향 호출 규칙에 따라
 * {@link CalcTaxFacade}(D=1, Common) 및 {@link AdjustStockFacade}(D=1, Inventory)만 참조한다.
 */
@Service
@LegacyRef(value = "PKG_ORDER.PROC_CREATE_ORDER_ITEM", source = "docs/sample/pkg_order.pkb:146-202")
@LegacyNote("[DDL-INFERRED] 단방향 호출: D=2 -> CalcTaxFacade(D=1), AdjustStockFacade(D=1). "
        + "DUP_VAL_ON_INDEX(DuplicateKeyException) -> -20211 변환. TB_ORDER_DTL 복합 PK 제약 확인 필요 (UC-DDL-06)")
public class CreateOrderItemFacade {

    private static final String LEGACY_REF = "PKG_ORDER.PROC_CREATE_ORDER_ITEM";
    private static final String LINE_STATUS_ACTIVE = "ACTIVE";

    private final CheckStockFunction checkStockFunction;
    private final ItemSelect itemSelect;
    private final CalcLineAmtFunction calcLineAmtFunction;
    private final CalcTaxFacade calcTaxFacade;
    private final OrderDtlUpdate orderDtlUpdate;
    private final AdjustStockFacade adjustStockFacade;

    public CreateOrderItemFacade(CheckStockFunction checkStockFunction,
                                 ItemSelect itemSelect,
                                 CalcLineAmtFunction calcLineAmtFunction,
                                 CalcTaxFacade calcTaxFacade,
                                 OrderDtlUpdate orderDtlUpdate,
                                 AdjustStockFacade adjustStockFacade) {
        this.checkStockFunction = checkStockFunction;
        this.itemSelect = itemSelect;
        this.calcLineAmtFunction = calcLineAmtFunction;
        this.calcTaxFacade = calcTaxFacade;
        this.orderDtlUpdate = orderDtlUpdate;
        this.adjustStockFacade = adjustStockFacade;
    }

    /**
     * 재고 확인, 단가/금액/세액 계산, {@code TB_ORDER_DTL} 등록, 재고 차감을 순서대로 수행한다.
     *
     * @param orderNo      주문번호
     * @param lineSeq      주문 상세 라인 순번
     * @param itemCd       품목 코드
     * @param orderQty     주문 수량 (양수 필수)
     * @param discountRate 할인율 (0~1 범위, null 시 0)
     * @return 계산된 라인 금액 요약 ({@link CreateOrderItemResult})
     * @throws OraApplicationException 판매 불가/재고 부족({@code -20210}), 품목 미존재({@code -20101}),
     *                                 중복 주문 라인({@code -20211}) 및 하위 검증 오류
     */
    @Transactional
    @LegacyRef(value = "PKG_ORDER.PROC_CREATE_ORDER_ITEM", source = "docs/sample/pkg_order.pkb:146-202")
    @LegacyNote("[DDL-INFERRED] DuplicateKeyException/OraDupValOnIndexException -> OraApplicationException(-20211)")
    public CreateOrderItemResult createOrderItem(String orderNo,
                                                 Integer lineSeq,
                                                 String itemCd,
                                                 Long orderQty,
                                                 BigDecimal discountRate) {
        CheckStockFunction.CheckStockResult stockResult = checkStockFunction.checkStock(itemCd, orderQty);
        if (!"Y".equals(stockResult.getAvailableYn())) {
            throw new OraApplicationException(
                    -20210,
                    "Item unavailable or insufficient stock: " + itemCd + ", shortage=" + stockResult.getShortageQty(),
                    LEGACY_REF
            );
        }

        ItemRes item = itemSelect.selectOneItemByCd(itemCd);
        if (item == null) {
            throw new OraApplicationException(-20101, "Item not found: " + itemCd, LEGACY_REF);
        }

        BigDecimal safeDiscountRate = discountRate != null ? discountRate : BigDecimal.ZERO;
        CalcLineAmtFunction.CalcLineAmtResult amtResult =
                calcLineAmtFunction.calcLineAmt(orderQty, item.getUnitPrice(), discountRate);

        BigDecimal lineGross = amtResult.getGrossAmt();
        BigDecimal lineDisc = amtResult.getDiscAmt();
        BigDecimal supplyAmt = lineGross.subtract(lineDisc);
        BigDecimal lineTax = calcTaxFacade.calcTax(supplyAmt, item.getTaxType());
        BigDecimal lineNet = supplyAmt.add(lineTax);

        OrderDtlInsertReq insertReq = new OrderDtlInsertReq(
                orderNo,
                lineSeq,
                itemCd,
                orderQty,
                item.getUnitPrice(),
                safeDiscountRate,
                lineGross,
                lineDisc,
                lineTax,
                lineNet,
                LINE_STATUS_ACTIVE
        );

        try {
            orderDtlUpdate.insertOrderDtl(insertReq);
        } catch (DuplicateKeyException | OraDupValOnIndexException ex) {
            throw new OraApplicationException(
                    -20211,
                    "Duplicate order line: " + orderNo + "/" + lineSeq,
                    LEGACY_REF,
                    ex
            );
        }

        adjustStockFacade.adjustStock(
                itemCd,
                orderNo,
                "OUT",
                orderQty,
                "Order create line=" + lineSeq
        );

        return new CreateOrderItemResult(lineGross, lineDisc, lineTax, lineNet);
    }

    /**
     * {@code PROC_CREATE_ORDER_ITEM}의 {@code OUT}/{@code IN OUT} 금액 파라미터 4종 분리 반환 객체.
     */
    public static final class CreateOrderItemResult {

        private final BigDecimal lineGross;
        private final BigDecimal lineDisc;
        private final BigDecimal lineTax;
        private final BigDecimal lineNet;

        public CreateOrderItemResult(BigDecimal lineGross,
                                     BigDecimal lineDisc,
                                     BigDecimal lineTax,
                                     BigDecimal lineNet) {
            this.lineGross = lineGross;
            this.lineDisc = lineDisc;
            this.lineTax = lineTax;
            this.lineNet = lineNet;
        }

        public BigDecimal getLineGross() {
            return lineGross;
        }

        public BigDecimal getLineDisc() {
            return lineDisc;
        }

        public BigDecimal getLineTax() {
            return lineTax;
        }

        public BigDecimal getLineNet() {
            return lineNet;
        }
    }
}
