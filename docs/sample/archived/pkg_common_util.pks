CREATE OR REPLACE PACKAGE PKG_COMMON_UTIL AS
    -- ========================================================================
    -- Common utility, numbering, tax/discount calculation, autonomous logging
    -- Target Oracle: 9i (9.2.x)
    -- ========================================================================

    -- [EX-TX] PRAGMA AUTONOMOUS_TRANSACTION audit logger
    PROCEDURE PROC_WRITE_AUDIT_LOG (
        p_pkg_name   IN VARCHAR2,
        p_proc_name  IN VARCHAR2,
        p_log_level  IN VARCHAR2,
        p_err_code   IN NUMBER,
        p_ref_key    IN VARCHAR2,
        p_log_msg    IN VARCHAR2
    );

    -- [EX-DBFUNC] Oracle SEQUENCE-based order number generator
    FUNCTION FUNC_NEXT_ORDER_NO (
        p_order_date IN VARCHAR2
    ) RETURN VARCHAR2;

    -- Leaf pure calculation (2Lv ~Function)
    FUNCTION FUNC_CALC_TAX (
        p_supply_amt IN NUMBER,
        p_tax_type   IN CHAR
    ) RETURN NUMBER;

    -- Leaf lookup ignoring NO_DATA_FOUND (2Lv ~Function)
    FUNCTION FUNC_GET_DISCOUNT_RATE (
        p_cust_id IN VARCHAR2
    ) RETURN NUMBER;

    -- [EX-DEAD] Unused legacy diagnostic function
    FUNCTION FUNC_UNUSED_LEGACY_PING RETURN VARCHAR2;

END PKG_COMMON_UTIL;
/
