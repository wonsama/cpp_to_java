package dev.wonsama.service.lv1.inventory;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.mapper.inventory.InvHistReadMapper;
import org.springframework.stereotype.Service;

/**
 * {@code TB_INV_HIST} 조회 전담 1Lv Service (시퀀스 채번 포함).
 */
@Service
@LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:93")
@LegacyNote("[EX-DBFUNC] SEQ_INV_HIST.NEXTVAL 비-CALLABLE 래핑")
public class InvHistSelect {

    private final InvHistReadMapper invHistReadMapper;

    public InvHistSelect(InvHistReadMapper invHistReadMapper) {
        this.invHistReadMapper = invHistReadMapper;
    }

    /**
     * {@code SEQ_INV_HIST.NEXTVAL} 채번.
     *
     * @return 다음 재고 이력 ID
     */
    @LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:93")
    @LegacyNote("[EX-DBFUNC] SEQ_INV_HIST.NEXTVAL 비-CALLABLE 래핑")
    public Long selectOneNextInvHistId() {
        return invHistReadMapper.selectOneNextInvHistId();
    }
}
