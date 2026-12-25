package dev.wonsama.mapper.inventory;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.inventory.InvHistInsertReq;
import org.apache.ibatis.annotations.Mapper;

/**
 * {@code TB_INV_HIST} Main Table 변경 전용 MyBatis CUD Mapper.
 */
@Mapper
@LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:89-101")
@LegacyNote("[DDL-INFERRED] TB_INV_HIST Main Table CUD Mapper")
public interface InvHistCudMapper {

    /**
     * {@code TB_INV_HIST} 재고 이동 이력 단건 등록.
     *
     * @param req 재고 이력 등록 요청
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:89-101")
    int insertInvHist(InvHistInsertReq req);
}
