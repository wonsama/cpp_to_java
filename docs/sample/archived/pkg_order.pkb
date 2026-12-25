CREATE OR REPLACE PACKAGE BODY PKG_ORDER AS

    FUNCTION FUNC_CALC_LINE_AMT (
        p_qty           IN  NUMBER,
        p_unit_price    IN  NUMBER,
        p_discount_rate IN  NUMBER,
        p_disc_amt      OUT NUMBER
    ) RETURN NUMBER IS
        v_gross NUMBER(15, 2);
        v_rate  NUMBER(5, 4);
    BEGIN
        IF NVL(p_qty, 0) <= 0 OR NVL(p_unit_price, 0) < 0 THEN
            RAISE_APPLICATION_ERROR(-20203, 'Invalid qty or unit price.');
        END IF;

        v_rate := NVL(p_discount_rate, 0);
        IF v_rate < 0 OR v_rate > 1 THEN
            RAISE_APPLICATION_ERROR(-20204, 'Discount rate must be between 0 and 1.');
        END IF;

        v_gross    := ROUND(p_qty * p_unit_price, 0);
        p_disc_amt := ROUND(v_gross * v_rate, 0);

        RETURN v_gross;
    END FUNC_CALC_LINE_AMT;

    PROCEDURE PROC_VALIDATE_ORDER_CREDIT (
        p_cust_id       IN     VARCHAR2,
        p_add_amt       IN     NUMBER,
        p_remain_credit IN OUT NUMBER
    ) IS
        v_status  VARCHAR2(10);
        v_limit   NUMBER(15, 2);
        v_balance NUMBER(15, 2);
    BEGIN
        SELECT CUST_STATUS, CREDIT_LIMIT, BALANCE_AMT
          INTO v_status, v_limit, v_balance
          FROM TB_CUST
         WHERE CUST_ID = p_cust_id;

        IF v_status <> 'ACTIVE' THEN
            RAISE_APPLICATION_ERROR(-20201, 'Customer is not active: ' || p_cust_id || ' (' || v_status || ')');
        END IF;

        p_remain_credit := v_limit - v_balance;

        IF NVL(p_add_amt, 0) > p_remain_credit THEN
            RAISE_APPLICATION_ERROR(
                -20202,
                'Credit limit exceeded. remain=' || p_remain_credit || ', req=' || p_add_amt
            );
        END IF;
    EXCEPTION
        WHEN NO_DATA_FOUND THEN
            RAISE_APPLICATION_ERROR(-20200, 'Customer not found: ' || p_cust_id);
        WHEN TOO_MANY_ROWS THEN
            RAISE_APPLICATION_ERROR(-20299, 'Duplicate customer rows detected: ' || p_cust_id);
    END PROC_VALIDATE_ORDER_CREDIT;

    PROCEDURE PROC_GET_ORDER_LIST (
        p_cust_id      IN  VARCHAR2,
        p_order_status IN  VARCHAR2,
        p_from_date    IN  VARCHAR2,
        p_to_date      IN  VARCHAR2,
        p_min_net_amt  IN  NUMBER,
        p_page_no      IN  NUMBER,
        p_page_size    IN  NUMBER,
        p_total_cnt    OUT NUMBER,
        p_result_cur   OUT SYS_REFCURSOR
    ) IS
        v_where     VARCHAR2(1000) := ' WHERE 1 = 1 ';
        v_cnt_sql   VARCHAR2(2000);
        v_data_sql  VARCHAR2(3000);
        v_page_no   NUMBER;
        v_page_size NUMBER;
        v_start_rn  NUMBER;
        v_end_rn    NUMBER;
    BEGIN
        v_page_no   := NVL(p_page_no, 1);
        v_page_size := NVL(p_page_size, 20);
        IF v_page_no < 1 THEN v_page_no := 1; END IF;
        IF v_page_size < 1 OR v_page_size > 200 THEN v_page_size := 20; END IF;

        v_start_rn := (v_page_no - 1) * v_page_size + 1;
        v_end_rn   := v_page_no * v_page_size;

        -- Dynamic SQL with fixed 5-bind placeholder strategy for Oracle 9i USING clause
        IF p_cust_id IS NOT NULL THEN
            v_where := v_where || ' AND O.CUST_ID = :b1 ';
        ELSE
            v_where := v_where || ' AND (:b1 IS NULL OR 1 = 1) ';
        END IF;

        IF p_order_status IS NOT NULL THEN
            v_where := v_where || ' AND O.ORDER_STATUS = :b2 ';
        ELSE
            v_where := v_where || ' AND (:b2 IS NULL OR 1 = 1) ';
        END IF;

        IF p_from_date IS NOT NULL THEN
            v_where := v_where || ' AND O.ORDER_DATE >= :b3 ';
        ELSE
            v_where := v_where || ' AND (:b3 IS NULL OR 1 = 1) ';
        END IF;

        IF p_to_date IS NOT NULL THEN
            v_where := v_where || ' AND O.ORDER_DATE <= :b4 ';
        ELSE
            v_where := v_where || ' AND (:b4 IS NULL OR 1 = 1) ';
        END IF;

        IF p_min_net_amt IS NOT NULL THEN
            v_where := v_where || ' AND O.NET_AMT >= :b5 ';
        ELSE
            v_where := v_where || ' AND (:b5 IS NULL OR 1 = 1) ';
        END IF;

        v_cnt_sql := 'SELECT COUNT(1) FROM TB_ORDER_MST O ' || v_where;

        EXECUTE IMMEDIATE v_cnt_sql
           INTO p_total_cnt
          USING p_cust_id, p_order_status, p_from_date, p_to_date, p_min_net_amt;

        -- Oracle 9i ROWNUM pagination (no FETCH FIRST / OFFSET)
        v_data_sql :=
            'SELECT ORDER_NO, CUST_ID, CUST_NAME, ORDER_DATE, ORDER_STATUS, ' ||
            '       GROSS_AMT, DISCOUNT_AMT, TAX_AMT, NET_AMT, MEMO ' ||
            '  FROM ( ' ||
            '    SELECT ROWNUM AS RN, INNER_Q.* ' ||
            '      FROM ( ' ||
            '        SELECT O.ORDER_NO, O.CUST_ID, C.CUST_NAME, O.ORDER_DATE, O.ORDER_STATUS, ' ||
            '               O.GROSS_AMT, O.DISCOUNT_AMT, O.TAX_AMT, O.NET_AMT, O.MEMO ' ||
            '          FROM TB_ORDER_MST O, TB_CUST C ' ||
            v_where ||
            '           AND O.CUST_ID = C.CUST_ID ' ||
            '         ORDER BY O.ORDER_DATE DESC, O.ORDER_NO DESC ' ||
            '      ) INNER_Q ' ||
            '     WHERE ROWNUM <= :b6 ' ||
            '  ) ' ||
            ' WHERE RN >= :b7';

        OPEN p_result_cur FOR v_data_sql
            USING p_cust_id, p_order_status, p_from_date, p_to_date, p_min_net_amt, v_end_rn, v_start_rn;
    END PROC_GET_ORDER_LIST;

    PROCEDURE PROC_CREATE_ORDER_ITEM (
        p_order_no      IN     VARCHAR2,
        p_line_seq      IN     NUMBER,
        p_item_cd       IN     VARCHAR2,
        p_order_qty     IN     NUMBER,
        p_discount_rate IN     NUMBER,
        p_line_gross    OUT    NUMBER,
        p_line_disc     OUT    NUMBER,
        p_line_tax      OUT    NUMBER,
        p_line_net      IN OUT NUMBER
    ) IS
        v_unit_price   NUMBER(15, 2);
        v_tax_type     CHAR(1);
        v_shortage     NUMBER(12, 0);
        v_avail        CHAR(1);
        v_supply_amt   NUMBER(15, 2);
        v_after_qty    NUMBER(12, 0);
    BEGIN
        v_avail := PKG_INVENTORY.FUNC_CHECK_STOCK(p_item_cd, p_order_qty, v_shortage);
        IF v_avail <> 'Y' THEN
            RAISE_APPLICATION_ERROR(
                -20210,
                'Item unavailable or insufficient stock: ' || p_item_cd || ', shortage=' || v_shortage
            );
        END IF;

        SELECT UNIT_PRICE, TAX_TYPE
          INTO v_unit_price, v_tax_type
          FROM TB_ITEM
         WHERE ITEM_CD = p_item_cd;

        p_line_gross := FUNC_CALC_LINE_AMT(p_order_qty, v_unit_price, p_discount_rate, p_line_disc);
        v_supply_amt := p_line_gross - p_line_disc;
        p_line_tax   := PKG_COMMON_UTIL.FUNC_CALC_TAX(v_supply_amt, v_tax_type);
        p_line_net   := v_supply_amt + p_line_tax;

        INSERT INTO TB_ORDER_DTL (
            ORDER_NO, LINE_SEQ, ITEM_CD, ORDER_QTY, UNIT_PRICE, DISCOUNT_RATE,
            LINE_GROSS_AMT, LINE_DISC_AMT, LINE_TAX_AMT, LINE_NET_AMT, LINE_STATUS, REG_DT
        ) VALUES (
            p_order_no, p_line_seq, p_item_cd, p_order_qty, v_unit_price, NVL(p_discount_rate, 0),
            p_line_gross, p_line_disc, p_line_tax, p_line_net, 'ACTIVE', SYSDATE
        );

        v_after_qty := 0;
        PKG_INVENTORY.PROC_ADJUST_STOCK(
            p_item_cd   => p_item_cd,
            p_order_no  => p_order_no,
            p_move_type => 'OUT',
            p_move_qty  => p_order_qty,
            p_remark    => 'Order create line=' || p_line_seq,
            p_after_qty => v_after_qty
        );
    EXCEPTION
        WHEN DUP_VAL_ON_INDEX THEN
            RAISE_APPLICATION_ERROR(-20211, 'Duplicate order line: ' || p_order_no || '/' || p_line_seq);
    END PROC_CREATE_ORDER_ITEM;

    PROCEDURE PROC_CANCEL_ORDER (
        p_order_no     IN  VARCHAR2,
        p_reason       IN  VARCHAR2,
        p_released_cnt OUT NUMBER,
        p_refund_amt   OUT NUMBER
    ) IS
        v_cust_id VARCHAR2(20);
        v_status  VARCHAR2(15);
        v_net_amt NUMBER(15, 2);
    BEGIN
        p_released_cnt := 0;
        p_refund_amt   := 0;

        SELECT CUST_ID, ORDER_STATUS, NET_AMT
          INTO v_cust_id, v_status, v_net_amt
          FROM TB_ORDER_MST
         WHERE ORDER_NO = p_order_no
           FOR UPDATE;

        IF v_status = 'CANCELLED' THEN
            RAISE_APPLICATION_ERROR(-20220, 'Order already cancelled: ' || p_order_no);
        END IF;

        PKG_INVENTORY.PROC_RELEASE_ORDER_STOCK(p_order_no, p_released_cnt);

        UPDATE TB_ORDER_MST
           SET ORDER_STATUS = 'CANCELLED',
               MEMO         = SUBSTR(NVL(MEMO, '') || ' [CANCEL:' || NVL(p_reason, '-') || ']', 1, 400),
               UPD_DT       = SYSDATE
         WHERE ORDER_NO     = p_order_no;

        -- Refund customer balance (never below zero)
        UPDATE TB_CUST
           SET BALANCE_AMT = CASE
                                 WHEN BALANCE_AMT - v_net_amt < 0 THEN 0
                                 ELSE BALANCE_AMT - v_net_amt
                             END,
               UPD_DT      = SYSDATE
         WHERE CUST_ID     = v_cust_id;

        p_refund_amt := v_net_amt;

        PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG(
            'PKG_ORDER', 'PROC_CANCEL_ORDER', 'INFO', 0,
            p_order_no,
            'Order cancelled. releasedLines=' || p_released_cnt || ', refund=' || p_refund_amt
        );
    EXCEPTION
        WHEN NO_DATA_FOUND THEN
            RAISE_APPLICATION_ERROR(-20221, 'Order not found: ' || p_order_no);
    END PROC_CANCEL_ORDER;

    PROCEDURE PROC_PLACE_ORDER_MAIN (
        p_cust_id    IN     VARCHAR2,
        p_order_date IN     VARCHAR2,
        p_items_spec IN     VARCHAR2,
        p_memo       IN     VARCHAR2,
        p_order_no   IN OUT VARCHAR2,
        p_net_amt    OUT    NUMBER,
        p_err_code   OUT    NUMBER,
        p_err_msg    OUT    VARCHAR2
    ) IS
        v_disc_rate   NUMBER(5, 4);
        v_remain      NUMBER(15, 2) := 0;
        v_order_date  VARCHAR2(8);
        v_spec        VARCHAR2(2000);
        v_token       VARCHAR2(200);
        v_pipe_pos    NUMBER;
        v_colon_pos   NUMBER;
        v_item_cd     VARCHAR2(20);
        v_qty         NUMBER(12, 0);
        v_line_seq    NUMBER(5, 0) := 0;
        v_line_gross  NUMBER(15, 2);
        v_line_disc   NUMBER(15, 2);
        v_line_tax    NUMBER(15, 2);
        v_line_net    NUMBER(15, 2);
        v_tot_gross   NUMBER(15, 2) := 0;
        v_tot_disc    NUMBER(15, 2) := 0;
        v_tot_tax     NUMBER(15, 2) := 0;
        v_tot_net     NUMBER(15, 2) := 0;
    BEGIN
        p_err_code := 0;
        p_err_msg  := 'OK';
        p_net_amt  := 0;

        IF p_items_spec IS NULL OR LENGTH(TRIM(p_items_spec)) = 0 THEN
            RAISE_APPLICATION_ERROR(-20230, 'Items spec is empty.');
        END IF;

        IF p_order_date IS NULL OR LENGTH(TRIM(p_order_date)) <> 8 THEN
            v_order_date := TO_CHAR(SYSDATE, 'YYYYMMDD');
        ELSE
            v_order_date := TRIM(p_order_date);
        END IF;

        SAVEPOINT SP_PLACE_ORDER;

        -- 1) Preliminary customer and discount check
        v_disc_rate := PKG_COMMON_UTIL.FUNC_GET_DISCOUNT_RATE(p_cust_id);
        PROC_VALIDATE_ORDER_CREDIT(p_cust_id, 0, v_remain);

        -- 2) Order number generation if not supplied
        IF p_order_no IS NULL OR LENGTH(TRIM(p_order_no)) = 0 THEN
            p_order_no := PKG_COMMON_UTIL.FUNC_NEXT_ORDER_NO(v_order_date);
        END IF;

        -- 3) Insert initial header
        INSERT INTO TB_ORDER_MST (
            ORDER_NO, CUST_ID, ORDER_DATE, ORDER_STATUS,
            GROSS_AMT, DISCOUNT_AMT, TAX_AMT, NET_AMT, MEMO, REG_DT
        ) VALUES (
            p_order_no, p_cust_id, v_order_date, 'CREATED',
            0, 0, 0, 0, SUBSTR(p_memo, 1, 400), SYSDATE
        );

        -- 4) Parse pipe-delimited items spec ("ITEM-A01:2|ITEM-B02:1") without REGEXP (Oracle 9i)
        v_spec := TRIM(p_items_spec);
        WHILE v_spec IS NOT NULL LOOP
            v_pipe_pos := INSTR(v_spec, '|');
            IF v_pipe_pos > 0 THEN
                v_token := TRIM(SUBSTR(v_spec, 1, v_pipe_pos - 1));
                v_spec  := TRIM(SUBSTR(v_spec, v_pipe_pos + 1));
            ELSE
                v_token := v_spec;
                v_spec  := NULL;
            END IF;

            IF v_token IS NOT NULL AND LENGTH(v_token) > 0 THEN
                v_colon_pos := INSTR(v_token, ':');
                IF v_colon_pos <= 1 THEN
                    RAISE_APPLICATION_ERROR(-20231, 'Invalid item token: ' || v_token);
                END IF;

                v_item_cd := TRIM(SUBSTR(v_token, 1, v_colon_pos - 1));
                v_qty     := TO_NUMBER(TRIM(SUBSTR(v_token, v_colon_pos + 1)));

                v_line_seq := v_line_seq + 1;
                v_line_net := 0;

                PROC_CREATE_ORDER_ITEM(
                    p_order_no      => p_order_no,
                    p_line_seq      => v_line_seq,
                    p_item_cd       => v_item_cd,
                    p_order_qty     => v_qty,
                    p_discount_rate => v_disc_rate,
                    p_line_gross    => v_line_gross,
                    p_line_disc     => v_line_disc,
                    p_line_tax      => v_line_tax,
                    p_line_net      => v_line_net
                );

                v_tot_gross := v_tot_gross + v_line_gross;
                v_tot_disc  := v_tot_disc  + v_line_disc;
                v_tot_tax   := v_tot_tax   + v_line_tax;
                v_tot_net   := v_tot_net   + v_line_net;
            END IF;
        END LOOP;

        IF v_line_seq = 0 THEN
            RAISE_APPLICATION_ERROR(-20232, 'No valid order lines parsed.');
        END IF;

        -- 5) Final credit check with actual net total
        PROC_VALIDATE_ORDER_CREDIT(p_cust_id, v_tot_net, v_remain);

        -- 6) Confirm header and update customer balance
        UPDATE TB_ORDER_MST
           SET ORDER_STATUS = 'CONFIRMED',
               GROSS_AMT    = v_tot_gross,
               DISCOUNT_AMT = v_tot_disc,
               TAX_AMT      = v_tot_tax,
               NET_AMT      = v_tot_net,
               UPD_DT       = SYSDATE
         WHERE ORDER_NO     = p_order_no;

        UPDATE TB_CUST
           SET BALANCE_AMT = BALANCE_AMT + v_tot_net,
               UPD_DT      = SYSDATE
         WHERE CUST_ID     = p_cust_id;

        p_net_amt := v_tot_net;

        PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG(
            'PKG_ORDER', 'PROC_PLACE_ORDER_MAIN', 'INFO', 0,
            p_order_no,
            'Order confirmed. cust=' || p_cust_id || ', lines=' || v_line_seq || ', net=' || v_tot_net
        );
    EXCEPTION
        WHEN VALUE_ERROR THEN
            ROLLBACK TO SP_PLACE_ORDER;
            p_err_code := -6502;
            p_err_msg  := 'Numeric conversion error while parsing items_spec.';
            PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG('PKG_ORDER', 'PROC_PLACE_ORDER_MAIN', 'ERROR', p_err_code, p_order_no, p_err_msg);
        WHEN INVALID_NUMBER THEN
            ROLLBACK TO SP_PLACE_ORDER;
            p_err_code := -1722;
            p_err_msg  := 'Invalid quantity format in items_spec.';
            PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG('PKG_ORDER', 'PROC_PLACE_ORDER_MAIN', 'ERROR', p_err_code, p_order_no, p_err_msg);
        WHEN DUP_VAL_ON_INDEX THEN
            ROLLBACK TO SP_PLACE_ORDER;
            p_err_code := -1;
            p_err_msg  := 'Duplicate order number: ' || p_order_no;
            PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG('PKG_ORDER', 'PROC_PLACE_ORDER_MAIN', 'ERROR', p_err_code, p_order_no, p_err_msg);
        WHEN OTHERS THEN
            ROLLBACK TO SP_PLACE_ORDER;
            p_err_code := SQLCODE;
            p_err_msg  := SUBSTR(SQLERRM, 1, 500);
            PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG('PKG_ORDER', 'PROC_PLACE_ORDER_MAIN', 'ERROR', p_err_code, p_order_no, p_err_msg);
    END PROC_PLACE_ORDER_MAIN;

END PKG_ORDER;
/
