package dev.wonsama.service.lv3.inventory;

import dev.wonsama.common.annotation.LegacyNote;
import dev.wonsama.common.annotation.LegacyRef;
import dev.wonsama.common.exception.OraApplicationException;
import dev.wonsama.common.exception.OraOthersException;
import dev.wonsama.dto.inventory.InvHistInsertReq;
import dev.wonsama.dto.inventory.ItemRes;
import dev.wonsama.dto.inventory.ItemStockUpdateReq;
import dev.wonsama.service.lv1.inventory.InvHistSelect;
import dev.wonsama.service.lv1.inventory.InvHistUpdate;
import dev.wonsama.service.lv1.inventory.ItemSelect;
import dev.wonsama.service.lv1.inventory.ItemUpdate;
import dev.wonsama.service.lv2.common.WriteAuditLogProcedure;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 재고 수량 조정 및 이력 기록 3Lv Facade ({@code Call Depth = 1}).
 *
 * <p>AS-IS {@code PKG_INVENTORY.PROC_ADJUST_STOCK}의 {@code IN OUT p_after_qty} 파라미터를
 * 반환값({@code long})으로 분리하고, {@code TB_ITEM} 비관적 잠금({@code FOR UPDATE}) 및
 * 독립 트랜잭션({@code REQUIRES_NEW}) 감사 로그 기록을 유지한다.
 */
@Service
@LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:39-114")
@LegacyNote("[EX-DBFUNC] [DDL-INFERRED] SEQ_INV_HIST.NEXTVAL은 InvHistSelect(1Lv) 비-CALLABLE 래핑. "
        + "재고 부족(-20105) 및 안전재고 미달 WARN 로그는 별도 Spring Bean(WriteAuditLogProcedure, REQUIRES_NEW) 호출로 롤백 시에도 보존. "
        + "TB_ITEM/TB_INV_HIST 길이·NULLABLE·FK 제약 확인 필요 (UC-DDL-03, UC-DDL-04, UC-DDL-08)")
public class AdjustStockFacade {

    private static final String LEGACY_REF = "PKG_INVENTORY.PROC_ADJUST_STOCK";
    private static final String LEGACY_PKG_NAME = "PKG_INVENTORY";
    private static final String LEGACY_PROC_NAME = "PROC_ADJUST_STOCK";
    private static final int MAX_REMARK_LEN = 200;

    private static final Set<String> SUPPORTED_MOVE_TYPES = new HashSet<>(
            Arrays.asList("IN", "OUT", "RESERVE", "RELEASE"));

    private final ItemSelect itemSelect;
    private final ItemUpdate itemUpdate;
    private final InvHistSelect invHistSelect;
    private final InvHistUpdate invHistUpdate;
    private final WriteAuditLogProcedure writeAuditLogProcedure;

    public AdjustStockFacade(ItemSelect itemSelect,
                             ItemUpdate itemUpdate,
                             InvHistSelect invHistSelect,
                             InvHistUpdate invHistUpdate,
                             WriteAuditLogProcedure writeAuditLogProcedure) {
        this.itemSelect = itemSelect;
        this.itemUpdate = itemUpdate;
        this.invHistSelect = invHistSelect;
        this.invHistUpdate = invHistUpdate;
        this.writeAuditLogProcedure = writeAuditLogProcedure;
    }

    /**
     * 품목 재고를 조정하고 재고 이동 이력을 등록한다.
     *
     * <p>PL/SQL {@code IN OUT p_after_qty}는 조정 후 재고 수량 반환값으로 분리하였다.
     *
     * @param itemCd   품목 코드
     * @param orderNo  관련 주문번호 (nullable)
     * @param moveType 이동 유형 ({@code IN}/{@code OUT}/{@code RESERVE}/{@code RELEASE}, null/빈 문자열 시 {@code OUT})
     * @param moveQty  이동 수량 (양수 필수)
     * @param remark   비고 (최대 200자 절삭, nullable)
     * @return 조정 후 재고 수량 ({@code p_after_qty})
     * @throws OraApplicationException 이동 수량 오류({@code -20103}), 미지원 이동 유형({@code -20104}),
     *                                 품목 미존재({@code -20101}), 재고 부족({@code -20105})
     */
    @Transactional
    @LegacyRef(value = "PKG_INVENTORY.PROC_ADJUST_STOCK", source = "docs/sample/pkg_inventory.pkb:39-114")
    @LegacyNote("[EX-DBFUNC] [DDL-INFERRED] FOR UPDATE 잠금 + SEQ_INV_HIST.NEXTVAL 채번 + REQUIRES_NEW WARN 로그")
    public long adjustStock(String itemCd, String orderNo, String moveType, Long moveQty, String remark) {
        String normalizedMoveType = (moveType == null || moveType.isEmpty())
                ? "OUT"
                : moveType.toUpperCase(Locale.ROOT);

        if (moveQty == null || moveQty <= 0L) {
            throw new OraApplicationException(-20103, "Move quantity must be positive.", LEGACY_REF);
        }

        if (!SUPPORTED_MOVE_TYPES.contains(normalizedMoveType)) {
            throw new OraApplicationException(-20104, "Unsupported move type: " + normalizedMoveType, LEGACY_REF);
        }

        ItemRes item = itemSelect.selectOneItemForUpdate(itemCd);
        if (item == null) {
            throw new OraApplicationException(-20101, "Item not found: " + itemCd, LEGACY_REF);
        }

        long beforeQty = item.getStockQty() != null ? item.getStockQty() : 0L;
        long safeStockQty = item.getSafeStockQty() != null ? item.getSafeStockQty() : 0L;
        long delta = ("OUT".equals(normalizedMoveType) || "RESERVE".equals(normalizedMoveType))
                ? -moveQty
                : moveQty;
        long afterQty = beforeQty + delta;

        if (afterQty < 0L) {
            writeAuditLogProcedure.writeAuditLog(
                    LEGACY_PKG_NAME,
                    LEGACY_PROC_NAME,
                    "WARN",
                    -20105,
                    itemCd,
                    "Insufficient stock. before=" + beforeQty + ", req=" + moveQty
            );
            throw new OraApplicationException(-20105, "Insufficient stock for item: " + itemCd, LEGACY_REF);
        }

        itemUpdate.updateItemStockQty(new ItemStockUpdateReq(itemCd, afterQty));

        Long histId = invHistSelect.selectOneNextInvHistId();
        if (histId == null) {
            throw new OraOthersException("SEQ_INV_HIST.NEXTVAL returned null", null, LEGACY_REF, null);
        }

        String safeOrderNo = (orderNo == null || orderNo.isEmpty()) ? null : orderNo;
        String safeRemark = normalizeRemark(remark);
        invHistUpdate.insertInvHist(new InvHistInsertReq(
                histId,
                itemCd,
                safeOrderNo,
                normalizedMoveType,
                moveQty,
                beforeQty,
                afterQty,
                safeRemark
        ));

        if (afterQty <= safeStockQty) {
            writeAuditLogProcedure.writeAuditLog(
                    LEGACY_PKG_NAME,
                    LEGACY_PROC_NAME,
                    "WARN",
                    0,
                    itemCd,
                    "Stock below safe threshold. after=" + afterQty + ", safe=" + safeStockQty
            );
        }

        return afterQty;
    }

    private String normalizeRemark(String remark) {
        if (remark == null || remark.isEmpty()) {
            return null;
        }
        return remark.length() > MAX_REMARK_LEN ? remark.substring(0, MAX_REMARK_LEN) : remark;
    }
}
