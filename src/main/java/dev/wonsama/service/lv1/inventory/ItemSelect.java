package dev.wonsama.service.lv1.inventory;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.inventory.ItemRes;
import dev.wonsama.mapper.inventory.ItemReadMapper;
import org.springframework.stereotype.Service;

/**
 * {@code TB_ITEM} 조회 전담 1Lv Service.
 */
@Service
@LegacyRef(value = "PKG_INVENTORY.FUNC_CHECK_STOCK", source = "docs/sample/pkg_inventory.pkb:17-20")
public class ItemSelect {

    private final ItemReadMapper itemReadMapper;

    public ItemSelect(ItemReadMapper itemReadMapper) {
        this.itemReadMapper = itemReadMapper;
    }

    /**
     * 품목 코드 기준 단건 조회.
     *
     * @param itemCd 품목 코드
     * @return 품목 정보 (미존재 시 {@code null})
     */
    @LegacyRef(value = "PKG_INVENTORY.FUNC_CHECK_STOCK", source = "docs/sample/pkg_inventory.pkb:17-20")
    public ItemRes selectOneItemByCd(String itemCd) {
        return itemReadMapper.selectOneItemByCd(itemCd);
    }

    /**
     * 품목 코드 기준 비관적 행 잠금 단건 조회 ({@code FOR UPDATE}).
     *
     * @param itemCd 품목 코드
     * @return 품목 정보 (미존재 시 {@code null})
     */
    @LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:60-64")
    public ItemRes selectOneItemForUpdate(String itemCd) {
        return itemReadMapper.selectOneItemForUpdate(itemCd);
    }

    /**
     * 품목 전체 건수 조회 ({@code CT-012} 보류 후보).
     *
     * @return 전체 품목 건수
     */
    @LegacyRef(value = "PKG_INVENTORY.PROC_LEGACY_DUMP_STOCK", source = "docs/sample/pkg_inventory.pkb:151-155")
    @LegacyNote("확인 필요 (외부 호출 여부 미확정, UC-EXT-02) — [EX-DEAD] 후보")
    public Long selectCountItems() {
        return itemReadMapper.selectCountItems();
    }
}
