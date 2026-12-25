CREATE OR REPLACE PACKAGE BODY PKG_SETTLEMENT AS

    PROCEDURE PROC_AGG_CUST_DAILY (
        p_settle_date IN  VARCHAR2,
        p_proc_cnt    OUT NUMBER,
        p_tot_net_amt OUT NUMBER
    ) IS
        CURSOR c_daily_agg IS
            SELECT O.CUST_ID,
                   COUNT(1)                    AS ORDER_CNT,
                   NVL(SUM(O.GROSS_AMT), 0)    AS GROSS_AMT,
                   NVL(SUM(O.DISCOUNT_AMT), 0) AS DISCOUNT_AMT,
                   NVL(SUM(O.TAX_AMT), 0)      AS TAX_AMT,
                   NVL(SUM(O.NET_AMT), 0)      AS NET_AMT
              FROM TB_ORDER_MST O
             WHERE O.ORDER_DATE   = p_settle_date
               AND O.ORDER_STATUS = 'CONFIRMED'
             GROUP BY O.CUST_ID;

        TYPE t_cust_tab  IS TABLE OF TB_SETTLE_MST.CUST_ID%TYPE      INDEX BY BINARY_INTEGER;
        TYPE t_cnt_tab   IS TABLE OF TB_SETTLE_MST.ORDER_CNT%TYPE    INDEX BY BINARY_INTEGER;
        TYPE t_amt_tab   IS TABLE OF TB_SETTLE_MST.NET_AMT%TYPE      INDEX BY BINARY_INTEGER;

        v_custs  t_cust_tab;
        v_cnts   t_cnt_tab;
        v_gross  t_amt_tab;
        v_discs  t_amt_tab;
        v_taxes  t_amt_tab;
        v_nets   t_amt_tab;

        v_settle_no VARCHAR2(20);
        v_batch_cnt NUMBER := 0;
    BEGIN
        p_proc_cnt    := 0;
        p_tot_net_amt := 0;

        OPEN c_daily_agg;
        LOOP
            FETCH c_daily_agg
             BULK COLLECT INTO v_custs, v_cnts, v_gross, v_discs, v_taxes, v_nets
            LIMIT 500;

            EXIT WHEN v_custs.COUNT = 0;

            -- Step 1: Bulk update existing rows (Oracle 9i FORALL safe pattern)
            FORALL i IN 1 .. v_custs.COUNT
                UPDATE TB_SETTLE_MST
                   SET ORDER_CNT     = v_cnts(i),
                       GROSS_AMT     = v_gross(i),
                       DISCOUNT_AMT  = v_discs(i),
                       TAX_AMT       = v_taxes(i),
                       NET_AMT       = v_nets(i),
                       SETTLE_STATUS = 'DONE',
                       UPD_DT        = SYSDATE
                 WHERE SETTLE_DATE   = p_settle_date
                   AND CUST_ID       = v_custs(i);

            -- Step 2: Insert missing rows identified by SQL%BULK_ROWCOUNT
            FOR i IN 1 .. v_custs.COUNT LOOP
                IF SQL%BULK_ROWCOUNT(i) = 0 THEN
                    SELECT 'STL' || p_settle_date || LPAD(TO_CHAR(SEQ_SETTLE_NO.NEXTVAL), 6, '0')
                      INTO v_settle_no
                      FROM DUAL;

                    INSERT INTO TB_SETTLE_MST (
                        SETTLE_DATE, CUST_ID, SETTLE_NO, ORDER_CNT,
                        GROSS_AMT, DISCOUNT_AMT, TAX_AMT, NET_AMT, SETTLE_STATUS, REG_DT
                    ) VALUES (
                        p_settle_date, v_custs(i), v_settle_no, v_cnts(i),
                        v_gross(i), v_discs(i), v_taxes(i), v_nets(i), 'DONE', SYSDATE
                    );
                END IF;

                p_proc_cnt    := p_proc_cnt + 1;
                p_tot_net_amt := p_tot_net_amt + v_nets(i);
            END LOOP;

            -- [EX-TX] Intermediate commit per chunk (500 rows)
            v_batch_cnt := v_batch_cnt + 1;
            COMMIT;
        END LOOP;
        CLOSE c_daily_agg;

        PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG(
            'PKG_SETTLEMENT', 'PROC_AGG_CUST_DAILY', 'INFO', 0,
            p_settle_date,
            'Aggregation done. chunks=' || v_batch_cnt || ', custs=' || p_proc_cnt || ', net=' || p_tot_net_amt
        );
    EXCEPTION
        WHEN OTHERS THEN
            IF c_daily_agg%ISOPEN THEN
                CLOSE c_daily_agg;
            END IF;
            ROLLBACK;
            RAISE;
    END PROC_AGG_CUST_DAILY;

    PROCEDURE PROC_GET_SETTLE_SUMMARY (
        p_from_date  IN  VARCHAR2,
        p_to_date    IN  VARCHAR2,
        p_result_cur OUT SYS_REFCURSOR
    ) IS
    BEGIN
        OPEN p_result_cur FOR
            SELECT S.SETTLE_DATE,
                   COUNT(DISTINCT S.CUST_ID)                 AS CUST_CNT,
                   NVL(SUM(S.ORDER_CNT), 0)                  AS TOTAL_ORDER_CNT,
                   NVL(SUM(S.GROSS_AMT), 0)                  AS TOTAL_GROSS_AMT,
                   NVL(SUM(S.DISCOUNT_AMT), 0)               AS TOTAL_DISC_AMT,
                   NVL(SUM(S.TAX_AMT), 0)                    AS TOTAL_TAX_AMT,
                   NVL(SUM(S.NET_AMT), 0)                    AS TOTAL_NET_AMT,
                   NVL(SUM(DECODE(C.CUST_GRADE, 'VIP', S.NET_AMT, 0)), 0) AS VIP_NET_AMT
              FROM TB_SETTLE_MST S, TB_CUST C
             WHERE S.CUST_ID     = C.CUST_ID
               AND S.SETTLE_DATE >= p_from_date
               AND S.SETTLE_DATE <= p_to_date
             GROUP BY S.SETTLE_DATE
             ORDER BY S.SETTLE_DATE DESC;
    END PROC_GET_SETTLE_SUMMARY;

    PROCEDURE PROC_RUN_DAILY_SETTLE_BATCH (
        p_settle_date IN  VARCHAR2,
        p_proc_cnt    OUT NUMBER,
        p_tot_net_amt OUT NUMBER,
        p_err_code    OUT NUMBER,
        p_err_msg     OUT VARCHAR2
    ) IS
        v_target_date VARCHAR2(8);
    BEGIN
        p_proc_cnt    := 0;
        p_tot_net_amt := 0;
        p_err_code    := 0;
        p_err_msg     := 'OK';

        IF p_settle_date IS NULL OR LENGTH(TRIM(p_settle_date)) <> 8 THEN
            v_target_date := TO_CHAR(SYSDATE, 'YYYYMMDD');
        ELSE
            v_target_date := TRIM(p_settle_date);
        END IF;

        PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG(
            'PKG_SETTLEMENT', 'PROC_RUN_DAILY_SETTLE_BATCH', 'INFO', 0,
            v_target_date,
            'Batch start.'
        );

        PROC_AGG_CUST_DAILY(v_target_date, p_proc_cnt, p_tot_net_amt);

        PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG(
            'PKG_SETTLEMENT', 'PROC_RUN_DAILY_SETTLE_BATCH', 'INFO', 0,
            v_target_date,
            'Batch complete. custs=' || p_proc_cnt || ', net=' || p_tot_net_amt
        );
    EXCEPTION
        WHEN OTHERS THEN
            p_err_code := SQLCODE;
            p_err_msg  := SUBSTR(SQLERRM, 1, 500);
            PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG(
                'PKG_SETTLEMENT', 'PROC_RUN_DAILY_SETTLE_BATCH', 'ERROR', p_err_code,
                v_target_date,
                'Batch failed: ' || p_err_msg
            );
    END PROC_RUN_DAILY_SETTLE_BATCH;

END PKG_SETTLEMENT;
/
