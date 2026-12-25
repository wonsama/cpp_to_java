package dev.wonsama.service.lv1.inventory;

import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.inventory.ItemStockUpdateReq;
import dev.wonsama.mapper.inventory.ItemCudMapper;
import org.springframework.stereotype.Service;

/**
 * {@code TB_ITEM} 변경 전담 1Lv Service.
 */
@Service
@LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:84-87")
public class ItemUpdate {

    private final ItemCudMapper itemCudMapper;

    public ItemUpdate(ItemCudMapper itemCudMapper) {
        this.itemCudMapper = itemCudMapper;
    }

    /**
     * 품목 재고 수량 갱신.
     *
     * @param req 품목 코드 및 갱신 후 재고 수량
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:84-87")
    public int updateItemStockQty(ItemStockUpdateReq req) {
        return itemCudMapper.updateItemStockQty(req);
    }
}
