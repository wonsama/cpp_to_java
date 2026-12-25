package dev.wonsama.service.lv1.inventory;

import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.dto.inventory.InvHistInsertReq;
import dev.wonsama.mapper.inventory.InvHistCudMapper;
import org.springframework.stereotype.Service;

/**
 * {@code TB_INV_HIST} 변경(등록) 전담 1Lv Service.
 */
@Service
@LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:89-101")
public class InvHistUpdate {

    private final InvHistCudMapper invHistCudMapper;

    public InvHistUpdate(InvHistCudMapper invHistCudMapper) {
        this.invHistCudMapper = invHistCudMapper;
    }

    /**
     * {@code TB_INV_HIST} 재고 이동 이력 단건 등록.
     *
     * @param req 재고 이력 등록 요청
     * @return 반영 건수
     */
    @LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:89-101")
    public int insertInvHist(InvHistInsertReq req) {
        return invHistCudMapper.insertInvHist(req);
    }
}
