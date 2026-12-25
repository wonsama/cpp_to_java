package dev.wonsama.mapper.inventory;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import org.apache.ibatis.annotations.Mapper;

/**
 * {@code TB_INV_HIST} Main Table 조회 전용 MyBatis Read Mapper.
 */
@Mapper
@LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:93")
@LegacyNote("[EX-DBFUNC] SEQ_INV_HIST.NEXTVAL 비-CALLABLE SELECT 래핑 (UC-DDL-08 속성 확인 필요)")
public interface InvHistReadMapper {

    /**
     * {@code SEQ_INV_HIST.NEXTVAL} 채번.
     *
     * @return 다음 재고 이력 ID
     */
    @LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:93")
    @LegacyNote("[EX-DBFUNC] [RW-PRIMARY] SEQ_INV_HIST.NEXTVAL 비-CALLABLE selectOne 래핑 (추후 R/W DataSource 물리 분리 시 Primary(RW) 커넥션 사용 필수)")
    Long selectOneNextInvHistId();
}
