package dev.wonsama.dto.inventory;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

/**
 * {@code TB_INV_HIST} 재고 이력 등록 요청 DTO.
 */
@LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:89-101")
@LegacyNote("[DDL-INFERRED] TB_INV_HIST ORDER_NO/REMARK NULLABLE·FK·HIST_ID 정밀도 확인 필요 (UC-DDL-04)")
public class InvHistInsertReq {

    @LegacyNote("[DDL-INFERRED] HIST_ID NUMBER (SEQ_INV_HIST.NEXTVAL) — 정밀도 확인 필요")
    private Long histId;

    @LegacyNote("[DDL-INFERRED] ITEM_CD VARCHAR2(20)")
    private String itemCd;

    @LegacyNote("[DDL-INFERRED] ORDER_NO VARCHAR2(20) — NULLABLE 확인 필요")
    private String orderNo;

    @LegacyNote("[DDL-INFERRED] MOVE_TYPE VARCHAR2(10) ('IN'|'OUT'|'RESERVE'|'RELEASE')")
    private String moveType;

    @LegacyNote("[DDL-INFERRED] MOVE_QTY NUMBER(12,0)")
    private Long moveQty;

    @LegacyNote("[DDL-INFERRED] BEFORE_QTY NUMBER(12,0)")
    private Long beforeQty;

    @LegacyNote("[DDL-INFERRED] AFTER_QTY NUMBER(12,0)")
    private Long afterQty;

    @LegacyNote("[DDL-INFERRED] REMARK VARCHAR2(200) (SUBSTR 근거) — NULLABLE 확인 필요")
    private String remark;

    public InvHistInsertReq() {
    }

    public InvHistInsertReq(Long histId, String itemCd, String orderNo, String moveType,
                            Long moveQty, Long beforeQty, Long afterQty, String remark) {
        this.histId = histId;
        this.itemCd = itemCd;
        this.orderNo = orderNo;
        this.moveType = moveType;
        this.moveQty = moveQty;
        this.beforeQty = beforeQty;
        this.afterQty = afterQty;
        this.remark = remark;
    }

    public Long getHistId() {
        return histId;
    }

    public void setHistId(Long histId) {
        this.histId = histId;
    }

    public String getItemCd() {
        return itemCd;
    }

    public void setItemCd(String itemCd) {
        this.itemCd = itemCd;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public String getMoveType() {
        return moveType;
    }

    public void setMoveType(String moveType) {
        this.moveType = moveType;
    }

    public Long getMoveQty() {
        return moveQty;
    }

    public void setMoveQty(Long moveQty) {
        this.moveQty = moveQty;
    }

    public Long getBeforeQty() {
        return beforeQty;
    }

    public void setBeforeQty(Long beforeQty) {
        this.beforeQty = beforeQty;
    }

    public Long getAfterQty() {
        return afterQty;
    }

    public void setAfterQty(Long afterQty) {
        this.afterQty = afterQty;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
