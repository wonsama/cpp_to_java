package dev.wonsama.dto.inventory;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;

import java.math.BigDecimal;
import java.util.Date;

/**
 * {@code TB_ITEM} 단건 조회 결과 DTO.
 *
 * <p>DDL 미제공 상태에서 {@code PKG_INVENTORY} / {@code PKG_ORDER} DML 단서를 기반으로 역추론하였다.
 */
@LegacyRef(value = "PKG_INVENTORY.FUNC_CHECK_STOCK", source = "docs/sample/pkg_inventory.pkb:17-20")
@LegacyNote("[DDL-INFERRED] TB_ITEM 정확한 컬럼 길이·미참조 컬럼(ITEM_NAME 등)·CHECK·NULLABLE 확인 필요 (UC-DDL-03)")
public class ItemRes {

    @LegacyNote("[DDL-INFERRED] ITEM_CD VARCHAR2(20) (PK 후보)")
    private String itemCd;

    @LegacyNote("[DDL-INFERRED] STOCK_QTY NUMBER(12,0)")
    private Long stockQty;

    @LegacyNote("[DDL-INFERRED] SALE_YN CHAR(1) ('Y'|'N') — 공백 패딩 주의")
    private String saleYn;

    @LegacyNote("[DDL-INFERRED] SAFE_STOCK_QTY NUMBER(12,0)")
    private Long safeStockQty;

    @LegacyNote("[DDL-INFERRED] UNIT_PRICE NUMBER(15,2)")
    private BigDecimal unitPrice;

    @LegacyNote("[DDL-INFERRED] TAX_TYPE CHAR(1) ('E'|'T') — 공백 패딩 주의")
    private String taxType;

    @LegacyNote("[DDL-INFERRED] UPD_DT DATE(SYSDATE) — ojdbc6/9i 호환을 위해 java.util.Date + jdbcType=TIMESTAMP 사용")
    private Date updDt;

    public ItemRes() {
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

    public String getSaleYn() {
        return saleYn;
    }

    public void setSaleYn(String saleYn) {
        this.saleYn = saleYn;
    }

    public Long getSafeStockQty() {
        return safeStockQty;
    }

    public void setSafeStockQty(Long safeStockQty) {
        this.safeStockQty = safeStockQty;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public String getTaxType() {
        return taxType;
    }

    public void setTaxType(String taxType) {
        this.taxType = taxType;
    }

    public Date getUpdDt() {
        return updDt;
    }

    public void setUpdDt(Date updDt) {
        this.updDt = updDt;
    }
}
