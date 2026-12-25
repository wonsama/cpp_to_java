CREATE OR REPLACE PACKAGE PKG_SETTLEMENT AS
    -- ========================================================================
    -- Daily settlement batch aggregation and reporting
    -- Target Oracle: 9i (9.2.x)
    -- ========================================================================

    -- [EX-PERF] [EX-TX] BULK COLLECT LIMIT 500 + FORALL + intermediate COMMIT
    PROCEDURE PROC_AGG_CUST_DAILY (
        p_settle_date IN  VARCHAR2,
        p_proc_cnt    OUT NUMBER,
        p_tot_net_amt OUT NUMBER
    );

    -- 3Lv ~Facade: daily settlement summary cursor (DECODE / NVL, Oracle 9i)
    PROCEDURE PROC_GET_SETTLE_SUMMARY (
        p_from_date  IN  VARCHAR2,
        p_to_date    IN  VARCHAR2,
        p_result_cur OUT SYS_REFCURSOR
    );

    -- 4Lv ~Orchestrator (C++ Batch Entry Point)
    PROCEDURE PROC_RUN_DAILY_SETTLE_BATCH (
        p_settle_date IN  VARCHAR2,
        p_proc_cnt    OUT NUMBER,
        p_tot_net_amt OUT NUMBER,
        p_err_code    OUT NUMBER,
        p_err_msg     OUT VARCHAR2
    );

END PKG_SETTLEMENT;
/
