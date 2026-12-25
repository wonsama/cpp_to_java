CREATE OR REPLACE PACKAGE PKG_INVENTORY AS
    -- ========================================================================
    -- Inventory verification, stock adjustment, order release
    -- Target Oracle: 9i (9.2.x)
    -- ========================================================================

    -- Leaf stock availability check (2Lv ~Function) with OUT shortage qty
    FUNCTION FUNC_CHECK_STOCK (
        p_item_cd      IN  VARCHAR2,
        p_req_qty      IN  NUMBER,
        p_shortage_qty OUT NUMBER
    ) RETURN CHAR;

    -- 3Lv ~Facade (Depth 1): adjust stock + write TB_INV_HIST + autonomous audit log
    PROCEDURE PROC_ADJUST_STOCK (
        p_item_cd    IN     VARCHAR2,
        p_order_no   IN     VARCHAR2,
        p_move_type  IN     VARCHAR2, -- IN, OUT, RESERVE, RELEASE
        p_move_qty   IN     NUMBER,
        p_remark     IN     VARCHAR2,
        p_after_qty  IN OUT NUMBER
    );

    -- 3Lv ~Facade (Depth 2): cursor loop releasing stock for a cancelled order
    PROCEDURE PROC_RELEASE_ORDER_STOCK (
        p_order_no     IN  VARCHAR2,
        p_released_cnt OUT NUMBER
    );

    -- [EX-DEAD] Deprecated manual stock dump procedure
    PROCEDURE PROC_LEGACY_DUMP_STOCK;

END PKG_INVENTORY;
/
