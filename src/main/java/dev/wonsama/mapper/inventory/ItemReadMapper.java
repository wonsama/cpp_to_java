package dev.wonsama.mapper.inventory;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.inventory.ItemRes;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * {@code TB_ITEM} Main Table 조회 전용 MyBatis Read Mapper.
 */
@Mapper
@LegacyRef(value = "PKG_INVENTORY.FUNC_CHECK_STOCK", source = "docs/sample/pkg_inventory.pkb:17-20")
@LegacyNote("[DDL-INFERRED] TB_ITEM Read Mapper (UC-DDL-03)")
public interface ItemReadMapper {

    /**
     * 품목 코드 기준 단건 조회.
     *
     * @param itemCd 품목 코드
     * @return 품목 정보 (미존재 시 {@code null})
     */
    @LegacyRef(value = "PKG_INVENTORY.FUNC_CHECK_STOCK", source = "docs/sample/pkg_inventory.pkb:17-20")
    ItemRes selectOneItemByCd(@Param("itemCd") String itemCd);

    /**
     * 품목 코드 기준 비관적 행 잠금 단건 조회 ({@code FOR UPDATE}).
     *
     * @param itemCd 품목 코드
     * @return 품목 정보 (미존재 시 {@code null})
     */
    @LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:60-64")
    @LegacyNote("[RW-PRIMARY] FOR UPDATE 행 잠금 조회 — 추후 R/W DataSource 물리 분리 시 Primary(RW) 커넥션 사용 필수")
    ItemRes selectOneItemForUpdate(@Param("itemCd") String itemCd);

    /**
     * 품목 전체 건수 조회 ({@code CT-012} 보류 후보 호환).
     *
     * @return 전체 품목 건수
     */
    @LegacyRef(value = "PKG_INVENTORY.PROC_LEGACY_DUMP_STOCK", source = "docs/sample/pkg_inventory.pkb:151-155")
    @LegacyNote("확인 필요 (외부 호출 여부 미확정, UC-EXT-02) — [EX-DEAD] 후보")
    Long selectCountItems();
}
