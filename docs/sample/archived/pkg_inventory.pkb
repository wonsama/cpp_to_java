CREATE OR REPLACE PACKAGE BODY PKG_INVENTORY AS

    FUNCTION FUNC_CHECK_STOCK (
        p_item_cd      IN  VARCHAR2,
        p_req_qty      IN  NUMBER,
        p_shortage_qty OUT NUMBER
    ) RETURN CHAR IS
        v_stock_qty NUMBER(12, 0);
        v_sale_yn   CHAR(1);
    BEGIN
        p_shortage_qty := 0;

        IF NVL(p_req_qty, 0) <= 0 THEN
            RAISE_APPLICATION_ERROR(-20102, 'Requested quantity must be positive.');
        END IF;

        SELECT STOCK_QTY, SALE_YN
          INTO v_stock_qty, v_sale_yn
          FROM TB_ITEM
         WHERE ITEM_CD = p_item_cd;

        IF v_sale_yn <> 'Y' THEN
            p_shortage_qty := p_req_qty;
            RETURN 'N';
        END IF;

        IF v_stock_qty >= p_req_qty THEN
            p_shortage_qty := 0;
            RETURN 'Y';
        ELSE
            p_shortage_qty := p_req_qty - v_stock_qty;
            RETURN 'N';
        END IF;
    EXCEPTION
        WHEN NO_DATA_FOUND THEN
            RAISE_APPLICATION_ERROR(-20101, 'Item not found: ' || p_item_cd);
    END FUNC_CHECK_STOCK;

    PROCEDURE PROC_ADJUST_STOCK (
        p_item_cd    IN     VARCHAR2,
        p_order_no   IN     VARCHAR2,
        p_move_type  IN     VARCHAR2,
        p_move_qty   IN     NUMBER,
        p_remark     IN     VARCHAR2,
        p_after_qty  IN OUT NUMBER
    ) IS
        v_before_qty NUMBER(12, 0);
        v_safe_qty   NUMBER(12, 0);
        v_delta      NUMBER(12, 0);
        v_move_type  VARCHAR2(10);
    BEGIN
        v_move_type := UPPER(NVL(p_move_type, 'OUT'));

        IF NVL(p_move_qty, 0) <= 0 THEN
            RAISE_APPLICATION_ERROR(-20103, 'Move quantity must be positive.');
        END IF;

        IF v_move_type NOT IN ('IN', 'OUT', 'RESERVE', 'RELEASE') THEN
            RAISE_APPLICATION_ERROR(-20104, 'Unsupported move type: ' || v_move_type);
        END IF;

        -- Row-level lock for concurrent stock integrity
        SELECT STOCK_QTY, SAFE_STOCK_QTY
          INTO v_before_qty, v_safe_qty
          FROM TB_ITEM
         WHERE ITEM_CD = p_item_cd
           FOR UPDATE;

        IF v_move_type IN ('OUT', 'RESERVE') THEN
            v_delta := -p_move_qty;
        ELSE
            v_delta := p_move_qty;
        END IF;

        p_after_qty := v_before_qty + v_delta;

        IF p_after_qty < 0 THEN
            PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG(
                'PKG_INVENTORY', 'PROC_ADJUST_STOCK', 'WARN', -20105,
                p_item_cd,
                'Insufficient stock. before=' || v_before_qty || ', req=' || p_move_qty
            );
            RAISE_APPLICATION_ERROR(-20105, 'Insufficient stock for item: ' || p_item_cd);
        END IF;

        UPDATE TB_ITEM
           SET STOCK_QTY = p_after_qty,
               UPD_DT    = SYSDATE
         WHERE ITEM_CD   = p_item_cd;

        INSERT INTO TB_INV_HIST (
            HIST_ID, ITEM_CD, ORDER_NO, MOVE_TYPE, MOVE_QTY, BEFORE_QTY, AFTER_QTY, REMARK, REG_DT
        ) VALUES (
            SEQ_INV_HIST.NEXTVAL,
            p_item_cd,
            p_order_no,
            v_move_type,
            p_move_qty,
            v_before_qty,
            p_after_qty,
            SUBSTR(p_remark, 1, 200),
            SYSDATE
        );

        -- Low stock alert logged via autonomous transaction
        IF p_after_qty <= v_safe_qty THEN
            PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG(
                'PKG_INVENTORY', 'PROC_ADJUST_STOCK', 'WARN', 0,
                p_item_cd,
                'Stock below safe threshold. after=' || p_after_qty || ', safe=' || v_safe_qty
            );
        END IF;
    EXCEPTION
        WHEN NO_DATA_FOUND THEN
            RAISE_APPLICATION_ERROR(-20101, 'Item not found: ' || p_item_cd);
    END PROC_ADJUST_STOCK;

    PROCEDURE PROC_RELEASE_ORDER_STOCK (
        p_order_no     IN  VARCHAR2,
        p_released_cnt OUT NUMBER
    ) IS
        CURSOR c_lines IS
            SELECT LINE_SEQ, ITEM_CD, ORDER_QTY
              FROM TB_ORDER_DTL
             WHERE ORDER_NO    = p_order_no
               AND LINE_STATUS = 'ACTIVE'
             ORDER BY LINE_SEQ;

        v_after_qty NUMBER(12, 0);
    BEGIN
        p_released_cnt := 0;

        FOR rec IN c_lines LOOP
            v_after_qty := 0;
            PROC_ADJUST_STOCK(
                p_item_cd   => rec.ITEM_CD,
                p_order_no  => p_order_no,
                p_move_type => 'RELEASE',
                p_move_qty  => rec.ORDER_QTY,
                p_remark    => 'Order cancel line=' || rec.LINE_SEQ,
                p_after_qty => v_after_qty
            );

            UPDATE TB_ORDER_DTL
               SET LINE_STATUS = 'CANCELLED'
             WHERE ORDER_NO    = p_order_no
               AND LINE_SEQ    = rec.LINE_SEQ;

            p_released_cnt := p_released_cnt + 1;
        END LOOP;
    END PROC_RELEASE_ORDER_STOCK;

    PROCEDURE PROC_LEGACY_DUMP_STOCK IS
        v_dummy NUMBER;
    BEGIN
        SELECT COUNT(1) INTO v_dummy FROM TB_ITEM;
    END PROC_LEGACY_DUMP_STOCK;

END PKG_INVENTORY;
/
