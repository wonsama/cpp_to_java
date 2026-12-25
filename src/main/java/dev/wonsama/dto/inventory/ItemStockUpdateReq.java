package dev.wonsama.dto.inventory;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

/**
 * {@code TB_ITEM.STOCK_QTY} 변경 요청 DTO.
 */
@LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:84-87")
@LegacyNote("[DDL-INFERRED] ITEM_CD VARCHAR2(20), STOCK_QTY NUMBER(12,0) 확인 필요 (UC-DDL-03)")
public class ItemStockUpdateReq {

    @LegacyNote("[DDL-INFERRED] ITEM_CD VARCHAR2(20)")
    private String itemCd;

    @LegacyNote("[DDL-INFERRED] STOCK_QTY NUMBER(12,0)")
    private Long stockQty;

    public ItemStockUpdateReq() {
    }

    public ItemStockUpdateReq(String itemCd, Long stockQty) {
        this.itemCd = itemCd;
        this.stockQty = stockQty;
    }

    public String getItemCd() {
        return itemCd;
    }

    public void setItemCd(String itemCd) {
        this.itemCd = itemCd;
    }

    public Long getStockQty() {
        return stockQty;
    }

    public void setStockQty(Long stockQty) {
        this.stockQty = stockQty;
    }
}
