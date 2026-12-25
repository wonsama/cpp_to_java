package dev.wonsama.mapper.inventory;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.inventory.ItemStockUpdateReq;
import org.apache.ibatis.annotations.Mapper;

/**
 * {@code TB_ITEM} Main Table 변경 전용 MyBatis CUD Mapper.
 */
@Mapper
@LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:84-87")
@LegacyNote("[DDL-INFERRED] TB_ITEM CUD Mapper (UC-DDL-03)")
public interface ItemCudMapper {

    /**
     * 품목 재고 수량 갱신.
     *
     * @param req 품목 코드 및 갱신 후 재고 수량
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:84-87")
    int updateItemStockQty(ItemStockUpdateReq req);
}
