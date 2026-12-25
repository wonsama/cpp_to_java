package dev.wonsama.service.lv2.inventory;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.common.exception.OraApplicationException;
import dev.wonsama.dto.inventory.ItemRes;
import dev.wonsama.service.lv1.inventory.ItemSelect;
import org.springframework.stereotype.Service;

/**
 * 품목 재고 가용 여부 확인 Leaf 2Lv Service.
 *
 * <p>AS-IS {@code PKG_INVENTORY.FUNC_CHECK_STOCK}의 반환값과 {@code OUT p_shortage_qty} 파라미터를
 * {@link CheckStockResult} 객체로 분리하여 반환한다.
 */
@Service
@LegacyRef(value = "PKG_INVENTORY.FUNC_CHECK_STOCK", source = "docs/sample/pkg_inventory.pkb:3-37")
@LegacyNote("[DDL-INFERRED] TB_ITEM.SALE_YN CHAR(1) 공백 패딩 주의 및 NULLABLE/CHECK 제약 확인 필요 (UC-DDL-03)")
public class CheckStockFunction {

    private static final String LEGACY_REF = "PKG_INVENTORY.FUNC_CHECK_STOCK";

    private final ItemSelect itemSelect;

    public CheckStockFunction(ItemSelect itemSelect) {
        this.itemSelect = itemSelect;
    }

    /**
     * 품목의 판매 가능 여부와 재고 부족 수량을 확인한다.
     *
     * @param itemCd 품목 코드
     * @param reqQty 요청 수량 (양수 필수)
     * @return 가용 여부({@code "Y"}/{@code "N"}) 및 부족 수량
     * @throws OraApplicationException 요청 수량이 0 이하인 경우({@code -20102}), 품목이 미존재하는 경우({@code -20101})
     */
    @LegacyRef(value = "PKG_INVENTORY.FUNC_CHECK_STOCK", source = "docs/sample/pkg_inventory.pkb:3-37")
    public CheckStockResult checkStock(String itemCd, Long reqQty) {
        if (reqQty == null || reqQty <= 0L) {
            throw new OraApplicationException(-20102, "Requested quantity must be positive.", LEGACY_REF);
        }

        ItemRes item = itemSelect.selectOneItemByCd(itemCd);
        if (item == null) {
            throw new OraApplicationException(-20101, "Item not found: " + itemCd, LEGACY_REF);
        }

        String saleYn = item.getSaleYn() != null ? item.getSaleYn().trim() : null;
        if (!"Y".equals(saleYn)) {
            return new CheckStockResult("N", reqQty);
        }

        long stockQty = item.getStockQty() != null ? item.getStockQty() : 0L;
        if (stockQty >= reqQty) {
            return new CheckStockResult("Y", 0L);
        }
        return new CheckStockResult("N", reqQty - stockQty);
    }

    /**
     * {@code FUNC_CHECK_STOCK} 반환값 및 {@code OUT p_shortage_qty} 분리 결과 객체.
     */
    public static final class CheckStockResult {

        private final String availableYn;
        private final long shortageQty;

        public CheckStockResult(String availableYn, long shortageQty) {
            this.availableYn = availableYn;
            this.shortageQty = shortageQty;
        }

        public String getAvailableYn() {
            return availableYn;
        }

        public long getShortageQty() {
            return shortageQty;
        }
    }
}
